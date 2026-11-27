import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Arrays;

public class GridDuelX extends JFrame {

    private static final String APP_TITLE = "GridDuel X — Network Tic-Tac-Toe";
    private static final int DEFAULT_PORT = 5055;

    // High-contrast dark palette
    private static final Color BG_DARK = new Color(15, 23, 42);
    private static final Color PANEL_DARK = new Color(30, 41, 59);
    private static final Color CARD_DARK = new Color(51, 65, 85);
    private static final Color TEXT_PRIMARY = new Color(248, 250, 252);
    private static final Color TEXT_MUTED = new Color(148, 163, 184);
    private static final Color COLOR_X = new Color(56, 189, 248);      // Sky blue
    private static final Color COLOR_O = new Color(251, 113, 133);     // Rose coral
    private static final Color COLOR_WIN = new Color(34, 197, 94);     // Emerald green
    private static final Color ACCENT_BTN = new Color(79, 70, 229);    // Indigo

    // Network & game state
    private volatile boolean isHosting = false;
    private volatile boolean connected = false;
    private volatile boolean rematchRequestedByMe = false;
    private volatile boolean rematchRequestedByPeer = false;

    private char myMark = ' ';
    private char currentTurn = 'X';
    private char[] board = new char[9];
    private boolean gameOver = false;

    private int scoreX = 0;
    private int scoreO = 0;
    private int scoreDraw = 0;

    private ServerSocket serverSocket;
    private Socket socket;
    private PrintWriter out;
    private BufferedReader in;
    private Thread listenerThread;
    private Thread acceptThread;

    // UI Components
    private JTextField hostField;
    private JTextField portField;
    private JButton hostBtn;
    private JButton joinBtn;
    private JButton disconnectBtn;
    private JButton rematchBtn;

    private JLabel statusLabel;
    private JLabel roleLabel;
    private JLabel scoreXLabel;
    private JLabel scoreOLabel;
    private JLabel scoreDrawLabel;
    private final JButton[] cellButtons = new JButton[9];

    public GridDuelX() {
        super(APP_TITLE);
        Arrays.fill(board, ' ');

        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setSize(540, 720);
        setMinimumSize(new Dimension(480, 640));
        setLocationRelativeTo(null);
        setIconImage(createAppIcon());

        initUI();
        updateBoardButtons();
        updateControlStates();

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                cleanupNetwork(true);
                dispose();
                System.exit(0);
            }
        });
    }

    /**
     * Generates a custom high-contrast application logo/icon programmatically.
     */
    private BufferedImage createAppIcon() {
        int size = 64;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = img.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        g2.setColor(new Color(30, 41, 59));
        g2.fill(new RoundRectangle2D.Float(2, 2, size - 4, size - 4, 16, 16));

        g2.setColor(new Color(99, 102, 241));
        g2.setStroke(new BasicStroke(3f));
        g2.draw(new RoundRectangle2D.Float(2, 2, size - 4, size - 4, 16, 16));

        // Draw stylized X on left and O on right
        g2.setStroke(new BasicStroke(5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.setColor(COLOR_X);
        g2.drawLine(13, 18, 27, 46);
        g2.drawLine(27, 18, 13, 46);

        g2.setColor(COLOR_O);
        g2.drawOval(35, 18, 16, 28);

        g2.dispose();
        return img;
    }

    private void initUI() {
        JPanel root = new JPanel(new BorderLayout(12, 12));
        root.setBackground(BG_DARK);
        root.setBorder(new EmptyBorder(16, 16, 16, 16));
        setContentPane(root);

        // Top Header + Connection Bar
        JPanel topContainer = new JPanel();
        topContainer.setLayout(new BoxLayout(topContainer, BoxLayout.Y_AXIS));
        topContainer.setBackground(BG_DARK);

        topContainer.add(createHeaderPanel());
        topContainer.add(Box.createVerticalStrut(10));
        topContainer.add(createConnectionPanel());
        topContainer.add(Box.createVerticalStrut(10));
        topContainer.add(createScoreAndStatusPanel());

        root.add(topContainer, BorderLayout.NORTH);

        // Center 3x3 Board
        root.add(createBoardPanel(), BorderLayout.CENTER);

        // Bottom Action Bar
        root.add(createBottomPanel(), BorderLayout.SOUTH);
    }

    private JPanel createHeaderPanel() {
        JPanel panel = new JPanel(new BorderLayout(12, 0));
        panel.setBackground(PANEL_DARK);
        panel.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(CARD_DARK, 1, true),
                new EmptyBorder(10, 14, 10, 14)
        ));

        JLabel iconBadge = new JLabel(new ImageIcon(createAppIcon().getScaledInstance(40, 40, Image.SCALE_SMOOTH)));
        panel.add(iconBadge, BorderLayout.WEST);

        JPanel titleBox = new JPanel(new GridLayout(2, 1));
        titleBox.setOpaque(false);

        JLabel titleLbl = new JLabel("GridDuel X");
        titleLbl.setFont(new Font("SansSerif", Font.BOLD, 20));
        titleLbl.setForeground(TEXT_PRIMARY);

        JLabel subLbl = new JLabel("Two-Computer Real-Time Tic-Tac-Toe");
        subLbl.setFont(new Font("SansSerif", Font.PLAIN, 12));
        subLbl.setForeground(TEXT_MUTED);

        titleBox.add(titleLbl);
        titleBox.add(subLbl);
        panel.add(titleBox, BorderLayout.CENTER);

        roleLabel = new JLabel("Role: Idle");
        roleLabel.setFont(new Font("SansSerif", Font.BOLD, 13));
        roleLabel.setForeground(TEXT_MUTED);
        panel.add(roleLabel, BorderLayout.EAST);

        return panel;
    }

    private JPanel createConnectionPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(PANEL_DARK);
        panel.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(CARD_DARK, 1, true),
                new EmptyBorder(10, 12, 10, 12)
        ));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 4, 4, 4);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JLabel hostLbl = createFieldLabel("Host IP:");
        hostField = new JTextField("127.0.0.1", 11);
        styleInput(hostField);

        JLabel portLbl = createFieldLabel("Port:");
        portField = new JTextField(String.valueOf(DEFAULT_PORT), 6);
        styleInput(portField);

        hostBtn = createActionButton("Create Game", ACCENT_BTN);
        joinBtn = createActionButton("Join Game", new Color(14, 116, 144));
        disconnectBtn = createActionButton("Disconnect", new Color(185, 28, 28));

        hostBtn.addActionListener(e -> startHosting());
        joinBtn.addActionListener(e -> joinGame());
        disconnectBtn.addActionListener(e -> {
            sendMessage("DISCONNECT");
            cleanupNetwork(false);
            setStatus("Disconnected from session.", TEXT_MUTED);
        });

        gbc.gridx = 0; gbc.gridy = 0; gbc.weightx = 0;
        panel.add(hostLbl, gbc);

        gbc.gridx = 1; gbc.gridy = 0; gbc.weightx = 1.0;
        panel.add(hostField, gbc);

        gbc.gridx = 2; gbc.gridy = 0; gbc.weightx = 0;
        panel.add(portLbl, gbc);

        gbc.gridx = 3; gbc.gridy = 0; gbc.weightx = 0.4;
        panel.add(portField, gbc);

        gbc.gridx = 0; gbc.gridy = 1; gbc.gridwidth = 2; gbc.weightx = 0.5;
        panel.add(hostBtn, gbc);

        gbc.gridx = 2; gbc.gridy = 1; gbc.gridwidth = 1; gbc.weightx = 0.25;
        panel.add(joinBtn, gbc);

        gbc.gridx = 3; gbc.gridy = 1; gbc.gridwidth = 1; gbc.weightx = 0.25;
        panel.add(disconnectBtn, gbc);

        return panel;
    }

    private JPanel createScoreAndStatusPanel() {
        JPanel container = new JPanel(new GridLayout(2, 1, 0, 8));
        container.setBackground(BG_DARK);

        JPanel scores = new JPanel(new GridLayout(1, 3, 8, 0));
        scores.setBackground(BG_DARK);

        scoreXLabel = createScoreCard("Player X", 0, COLOR_X);
        scoreDrawLabel = createScoreCard("Draws", 0, TEXT_MUTED);
        scoreOLabel = createScoreCard("Player O", 0, COLOR_O);

        scores.add(scoreXLabel);
        scores.add(scoreDrawLabel);
        scores.add(scoreOLabel);
        container.add(scores);

        statusLabel = new JLabel("Create a game as Host (X) or Join an existing game as Guest (O).", SwingConstants.CENTER);
        statusLabel.setFont(new Font("SansSerif", Font.BOLD, 13));
        statusLabel.setForeground(TEXT_PRIMARY);
        statusLabel.setOpaque(true);
        statusLabel.setBackground(PANEL_DARK);
        statusLabel.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(CARD_DARK, 1, true),
                new EmptyBorder(8, 10, 8, 10)
        ));
        container.add(statusLabel);

        return container;
    }

    private JLabel createScoreCard(String title, int val, Color accent) {
        JLabel lbl = new JLabel(title + ": " + val, SwingConstants.CENTER);
        lbl.setFont(new Font("SansSerif", Font.BOLD, 14));
        lbl.setForeground(accent);
        lbl.setOpaque(true);
        lbl.setBackground(PANEL_DARK);
        lbl.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(CARD_DARK, 1, true),
                new EmptyBorder(8, 8, 8, 8)
        ));
        return lbl;
    }

    private JPanel createBoardPanel() {
        JPanel gridPanel = new JPanel(new GridLayout(3, 3, 10, 10));
        gridPanel.setBackground(BG_DARK);
        gridPanel.setBorder(new EmptyBorder(4, 20, 4, 20));

        for (int i = 0; i < 9; i++) {
            final int index = i;
            JButton btn = new JButton("");
            btn.setFont(new Font("SansSerif", Font.BOLD, 54));
            btn.setFocusPainted(false);
            btn.setBackground(PANEL_DARK);
            btn.setForeground(TEXT_PRIMARY);
            btn.setBorder(new LineBorder(CARD_DARK, 2, true));
            btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            btn.addActionListener(e -> handleCellClick(index));
            cellButtons[i] = btn;
            gridPanel.add(btn);
        }
        return gridPanel;
    }

    private JPanel createBottomPanel() {
        JPanel bottom = new JPanel(new BorderLayout(10, 0));
        bottom.setBackground(BG_DARK);

        rematchBtn = createActionButton("Request Rematch", new Color(22, 163, 74));
        rematchBtn.addActionListener(e -> requestRematch());

        bottom.add(rematchBtn, BorderLayout.CENTER);
        return bottom;
    }

    private JLabel createFieldLabel(String text) {
        JLabel lbl = new JLabel(text);
        lbl.setFont(new Font("SansSerif", Font.BOLD, 12));
        lbl.setForeground(TEXT_PRIMARY);
        return lbl;
    }

    private void styleInput(JTextField field) {
        field.setFont(new Font("Monospaced", Font.PLAIN, 13));
        field.setBackground(BG_DARK);
        field.setForeground(TEXT_PRIMARY);
        field.setCaretColor(TEXT_PRIMARY);
        field.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(CARD_DARK, 1, true),
                new EmptyBorder(6, 8, 6, 8)
        ));
    }

    private JButton createActionButton(String text, Color bg) {
        JButton btn = new JButton(text);
        btn.setFont(new Font("SansSerif", Font.BOLD, 12));
        btn.setBackground(bg);
        btn.setForeground(Color.WHITE);
        btn.setFocusPainted(false);
        btn.setBorder(new EmptyBorder(8, 12, 8, 12));
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return btn;
    }

    private int parseAndValidatePort() {
        String raw = portField.getText().trim();
        try {
            int port = Integer.parseInt(raw);
            if (port < 1024 || port > 65535) {
                showError("Port must be between 1024 and 65535.");
                return -1;
            }
            return port;
        } catch (NumberFormatException ex) {
            showError("Please enter a valid numeric port (e.g., 5055).");
            return -1;
        }
    }

    private void startHosting() {
        int port = parseAndValidatePort();
        if (port == -1) return;

        cleanupNetwork(false);
        isHosting = true;
        myMark = 'X';

        try {
            serverSocket = new ServerSocket();
            serverSocket.setReuseAddress(true);
            serverSocket.bind(new InetSocketAddress(port));
        } catch (IOException ex) {
            isHosting = false;
            myMark = ' ';
            updateControlStates();
            showError("Unable to start server on port " + port + ": " + ex.getMessage());
            return;
        }

        resetScoresAndBoard();
        roleLabel.setText("Role: Host (X)");
        roleLabel.setForeground(COLOR_X);
        setStatus("Hosting on port " + port + ". Waiting for Player O to join...", COLOR_X);
        updateControlStates();

        acceptThread = new Thread(() -> {
            try {
                Socket accepted = serverSocket.accept();
                setupPeerConnection(accepted);
            } catch (IOException ex) {
                if (isHosting && !connected) {
                    SwingUtilities.invokeLater(() -> {
                        setStatus("Hosting stopped.", TEXT_MUTED);
                        cleanupNetwork(false);
                    });
                }
            }
        }, "GridDuelX-Accept");
        acceptThread.setDaemon(true);
        acceptThread.start();
    }

    private void joinGame() {
        String host = hostField.getText().trim();
        if (host.isEmpty()) {
            showError("Please enter a valid Host IP address or hostname.");
            return;
        }
        int port = parseAndValidatePort();
        if (port == -1) return;

        cleanupNetwork(false);
        isHosting = false;
        myMark = 'O';

        resetScoresAndBoard();
        roleLabel.setText("Role: Guest (O)");
        roleLabel.setForeground(COLOR_O);
        setStatus("Connecting to " + host + ":" + port + "...", TEXT_PRIMARY);
        hostBtn.setEnabled(false);
        joinBtn.setEnabled(false);

        Thread connectThread = new Thread(() -> {
            try {
                Socket clientSocket = new Socket();
                clientSocket.connect(new InetSocketAddress(host, port), 5000);
                setupPeerConnection(clientSocket);
            } catch (IOException ex) {
                SwingUtilities.invokeLater(() -> {
                    showError("Could not connect to " + host + ":" + port + "\n" + ex.getMessage());
                    cleanupNetwork(false);
                    setStatus("Connection failed. Check IP, port, and firewall.", COLOR_O);
                });
            }
        }, "GridDuelX-Connect");
        connectThread.setDaemon(true);
        connectThread.start();
    }

    private synchronized void setupPeerConnection(Socket peerSocket) throws IOException {
        this.socket = peerSocket;
        this.socket.setTcpNoDelay(true);
        this.out = new PrintWriter(socket.getOutputStream(), true);
        this.in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
        this.connected = true;
        this.currentTurn = 'X';
        this.gameOver = false;
        this.rematchRequestedByMe = false;
        this.rematchRequestedByPeer = false;

        SwingUtilities.invokeLater(() -> {
            updateControlStates();
            updateTurnStatus();
            updateBoardButtons();
        });

        listenerThread = new Thread(this::listenLoop, "GridDuelX-Listener");
        listenerThread.setDaemon(true);
        listenerThread.start();
    }

    private void listenLoop() {
        try {
            String line;
            while (connected && in != null && (line = in.readLine()) != null) {
                final String msg = line.trim();
                SwingUtilities.invokeLater(() -> processMessage(msg));
            }
        } catch (IOException ignored) {
            // Handled below on loop exit
        } finally {
            if (connected) {
                SwingUtilities.invokeLater(() -> {
                    setStatus("Opponent disconnected unexpectedly.", COLOR_O);
                    cleanupNetwork(false);
                });
            }
        }
    }

    private void processMessage(String msg) {
        if (msg.startsWith("MOVE:")) {
            String[] parts = msg.split(":");
            if (parts.length == 3) {
                try {
                    int idx = Integer.parseInt(parts[1]);
                    char mark = parts[2].charAt(0);
                    applyRemoteMove(idx, mark);
                } catch (NumberFormatException ignored) {
                }
            }
        } else if ("REMATCH".equals(msg)) {
            rematchRequestedByPeer = true;
            if (rematchRequestedByMe) {
                startNewRound();
            } else {
                setStatus("Opponent wants a rematch! Click 'Request Rematch' to accept.", COLOR_WIN);
            }
        } else if ("DISCONNECT".equals(msg)) {
            setStatus("Opponent left the game.", COLOR_O);
            cleanupNetwork(false);
        }
    }

    private void handleCellClick(int index) {
        if (!connected || gameOver || currentTurn != myMark || board[index] != ' ') {
            return;
        }

        board[index] = myMark;
        sendMessage("MOVE:" + index + ":" + myMark);
        evaluateAfterMove();
    }

    private void applyRemoteMove(int index, char mark) {
        if (!connected || gameOver || index < 0 || index >= 9 || board[index] != ' ') {
            return;
        }
        board[index] = mark;
        evaluateAfterMove();
    }

    private void evaluateAfterMove() {
        int[] winLine = findWinningLine();
        if (winLine != null) {
            gameOver = true;
            char winner = board[winLine[0]];
            if (winner == 'X') {
                scoreX++;
            } else {
                scoreO++;
            }
            updateScoreLabels();
            highlightWin(winLine);
            disableAllBoardButtons();

            if (winner == myMark) {
                setStatus("You (" + myMark + ") win the round! Click Request Rematch to play again.", COLOR_WIN);
            } else {
                setStatus("Player " + winner + " wins the round! Click Request Rematch to play again.", COLOR_WIN);
            }
            updateControlStates();
            return;
        }

        if (isBoardFull()) {
            gameOver = true;
            scoreDraw++;
            updateScoreLabels();
            disableAllBoardButtons();
            setStatus("It's a draw! Click Request Rematch to play again.", TEXT_PRIMARY);
            updateControlStates();
            return;
        }

        currentTurn = (currentTurn == 'X') ? 'O' : 'X';
        updateBoardButtons();
        updateTurnStatus();
    }

    private void requestRematch() {
        if (!connected || !gameOver) return;
        rematchRequestedByMe = true;
        rematchBtn.setEnabled(false);
        sendMessage("REMATCH");

        if (rematchRequestedByPeer) {
            startNewRound();
        } else {
            setStatus("Rematch requested. Waiting for opponent...", TEXT_PRIMARY);
        }
    }

    private void startNewRound() {
        Arrays.fill(board, ' ');
        currentTurn = 'X';
        gameOver = false;
        rematchRequestedByMe = false;
        rematchRequestedByPeer = false;

        resetCellStyles();
        updateBoardButtons();
        updateTurnStatus();
        updateControlStates();
    }

    private int[] findWinningLine() {
        int[][] lines = {
                {0, 1, 2}, {3, 4, 5}, {6, 7, 8}, // Rows
                {0, 3, 6}, {1, 4, 7}, {2, 5, 8}, // Columns
                {0, 4, 8}, {2, 4, 6}           // Diagonals
        };
        for (int[] line : lines) {
            char a = board[line[0]];
            if (a != ' ' && a == board[line[1]] && a == board[line[2]]) {
                return line;
            }
        }
        return null;
    }

    private boolean isBoardFull() {
        for (char c : board) {
            if (c == ' ') return false;
        }
        return true;
    }

    private void highlightWin(int[] winLine) {
        updateBoardButtons();
        for (int idx : winLine) {
            cellButtons[idx].setBackground(new Color(20, 83, 45));
            cellButtons[idx].setBorder(new LineBorder(COLOR_WIN, 3, true));
        }
    }

    private void resetCellStyles() {
        for (JButton btn : cellButtons) {
            btn.setText("");
            btn.setBackground(PANEL_DARK);
            btn.setForeground(TEXT_PRIMARY);
            btn.setBorder(new LineBorder(CARD_DARK, 2, true));
        }
    }

    private void updateBoardButtons() {
        for (int i = 0; i < 9; i++) {
            JButton btn = cellButtons[i];
            char mark = board[i];
            btn.setText(mark == ' ' ? "" : String.valueOf(mark));
            if (mark == 'X') {
                btn.setForeground(COLOR_X);
            } else if (mark == 'O') {
                btn.setForeground(COLOR_O);
            } else {
                btn.setForeground(TEXT_PRIMARY);
            }
            btn.setEnabled(connected && !gameOver && currentTurn == myMark && mark == ' ');
        }
    }

    private void disableAllBoardButtons() {
        for (JButton btn : cellButtons) {
            btn.setEnabled(false);
        }
    }

    private void updateTurnStatus() {
        if (!connected) return;
        if (currentTurn == myMark) {
            setStatus("Your turn (" + myMark + ") — select an empty square.", COLOR_WIN);
        } else {
            setStatus("Opponent's turn (" + currentTurn + ") — waiting for move...", TEXT_MUTED);
        }
    }

    private void updateScoreLabels() {
        scoreXLabel.setText("Player X: " + scoreX);
        scoreOLabel.setText("Player O: " + scoreO);
        scoreDrawLabel.setText("Draws: " + scoreDraw);
    }

    private void resetScoresAndBoard() {
        scoreX = 0;
        scoreO = 0;
        scoreDraw = 0;
        updateScoreLabels();
        Arrays.fill(board, ' ');
        gameOver = false;
        currentTurn = 'X';
        resetCellStyles();
    }

    private void updateControlStates() {
        boolean activeSession = connected || isHosting;
        hostBtn.setEnabled(!activeSession);
        joinBtn.setEnabled(!activeSession);
        hostField.setEnabled(!activeSession);
        portField.setEnabled(!activeSession);
        disconnectBtn.setEnabled(activeSession);
        rematchBtn.setEnabled(connected && gameOver && !rematchRequestedByMe);

        if (!activeSession) {
            roleLabel.setText("Role: Idle");
            roleLabel.setForeground(TEXT_MUTED);
            disableAllBoardButtons();
        }
    }

    private synchronized void sendMessage(String msg) {
        if (out != null && connected) {
            out.println(msg);
        }
    }

    private synchronized void cleanupNetwork(boolean silent) {
        connected = false;
        isHosting = false;
        myMark = ' ';
        rematchRequestedByMe = false;
        rematchRequestedByPeer = false;

        try {
            if (in != null) in.close();
        } catch (IOException ignored) {
        }
        if (out != null) {
            out.close();
        }
        try {
            if (socket != null && !socket.isClosed()) socket.close();
        } catch (IOException ignored) {
        }
        try {
            if (serverSocket != null && !serverSocket.isClosed()) serverSocket.close();
        } catch (IOException ignored) {
        }

        in = null;
        out = null;
        socket = null;
        serverSocket = null;

        if (!silent) {
            SwingUtilities.invokeLater(this::updateControlStates);
        }
    }

    private void setStatus(String text, Color color) {
        statusLabel.setText(text);
        statusLabel.setForeground(color);
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "GridDuel X Notice", JOptionPane.WARNING_MESSAGE);
    }

    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
        }
        SwingUtilities.invokeLater(() -> new GridDuelX().setVisible(true));
    }
}