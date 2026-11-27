# \# GridDuel X — Two-Computer Real-Time Multiplayer Tic-Tac-Toe

# 

# \*\*GridDuel X\*\* is a desktop Multiplayer Tic-Tac-Toe application built in Java using \*\*Swing/AWT\*\* for the graphical user interface and \*\*TCP Socket Programming (`ServerSocket` / `Socket`)\*\* for real-time two-computer gameplay. Designed as an individual internal Java programming project, it supports hosting and joining sessions over a network or across two local instances, complete with turn enforcement, winner/draw detection, score tracking, mutual rematch handling, and graceful disconnect recovery.

# 

# \---

# 

# \## Project Requirements \& Internal Guidelines Alignment

# 

# \* \*\*Individual Implementation:\*\* Developed independently as a standalone single-file Java application (`GridDuelX.java`) with custom branding, layout, and networking protocol.

# \* \*\*Graphical User Interface (GUI):\*\* Built with Java Swing (`JFrame`, `JButton`, `JLabel`, `JTextField`, `JOptionPane`) and AWT (`BorderLayout`, `GridLayout`, `GridBagLayout`, `BoxLayout`, `Color`, `Font`).

# \* \*\*Custom Logo \& Application Icon:\*\* Programmatically rendered using `BufferedImage` and `Graphics2D` in `createAppIcon()` so the window title icon and header emblem render reliably without external asset path errors.

# \* \*\*Core Java Concepts Used:\*\*

# &#x20; \* \*\*Object-Oriented Programming (OOP):\*\* Modular class structure extending `JFrame` with dedicated helper methods for UI creation, networking, validation, and game state evaluation.

# &#x20; \* \*\*Socket Programming (`java.net`):\*\* `ServerSocket` for hosting a game on a user-specified port (default `5055`) and `Socket` for connecting to a host IP and port.

# &#x20; \* \*\*Multithreading \& EDT Safety:\*\* Dedicated background daemon threads (`acceptThread`, `connectThread`, `listenerThread`) handle blocking network I/O while `SwingUtilities.invokeLater()` safely updates Swing UI components on the Event Dispatch Thread (EDT).

# &#x20; \* \*\*Exception \& Input Handling:\*\* Validates numeric port ranges (`1024`–`65535`) and non-empty host addresses, and catches `IOException` / `NumberFormatException` cleanly with user-friendly dialogs and status updates.

# \* \*\*Windows Executable \& Installer Support:\*\* Can be packaged into a JAR and converted into a Windows `.exe` application (`jpackage` / Launch4j) and installer (Inno Setup) for standalone testing and demonstration.

# 

# \---

# 

# \## Key Features

# 

# \* \*\*Create / Join Game:\*\*

# &#x20; \* \*\*Host (Player X):\*\* Starts a `ServerSocket` on the selected port and waits for an incoming connection.

# &#x20; \* \*\*Guest (Player O):\*\* Connects to the host's IP address (e.g., `127.0.0.1` for local testing or the host PC's LAN IPv4 address across two computers) and port.

# \* \*\*Real-Time Moves \& Turn Management:\*\*

# &#x20; \* `X` always starts first, followed by alternating turns with `O`.

# &#x20; \* Board cells automatically lock when a session is inactive, the game is over, a cell is already occupied, or it is the opponent's turn.

# \* \*\*Winner Detection \& Score Tracking:\*\*

# &#x20; \* Checks all 3 rows, 3 columns, and 2 diagonals after every move.

# &#x20; \* Highlights winning cells, announces round results (win or draw), and updates live counters for \*\*Player X\*\*, \*\*Draws\*\*, and \*\*Player O\*\*.

# \* \*\*Rematch Support:\*\*

# &#x20; \* Either player can click \*\*Request Rematch\*\* after a round ends. The board and turn order reset once both players agree, while cumulative scores are preserved.

# \* \*\*Disconnect \& Error Handling:\*\*

# &#x20; \* Notifies the opponent on manual disconnect or unexpected socket closure/network drop, cleans up open sockets/streams, and returns controls to a clean state so a new game can be hosted or joined.

# 

# \---

# 

# \## Network Protocol Overview

# 

# Communication between the Host (`X`) and Guest (`O`) uses line-based text messages over `PrintWriter` and `BufferedReader` with `setTcpNoDelay(true)` for low-latency move delivery:

# 

# \* `MOVE:<cellIndex>:<mark>` — Sends a move (`0`–`8`) and mark (`X` or `O`) when a valid cell is played.

# \* `REMATCH` — Signals that the current player wants a rematch for the next round.

# \* `DISCONNECT` — Notifies the peer before closing the active connection.

# 

# \---

# 

# \## How to Compile and Run

# 

# \### 1. Compile the Source Code

# ```cmd

# cd /d "C:\\Users\\computer place\\OneDrive\\Desktop\\JAVA\_INTERNAL"

# javac GridDuelX.java

