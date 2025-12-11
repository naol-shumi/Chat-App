import javax.swing.*;
import java.awt.*;
import java.io.*;
import java.net.*;
import java.util.*;

public class ChatServer {
    private static final int PORT = 12345;
    private static Set<ClientHandler> clients = Collections.synchronizedSet(new HashSet<>());

    private JFrame frame;
    private JTextArea chatArea;
    private JTextField inputField;
    private JButton sendButton;
    private DefaultListModel<String> clientListModel;

    public ChatServer() {
        frame = new JFrame("Chat Server");
        frame.setSize(600, 400);
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setLayout(new BorderLayout());

        // Chat area
        chatArea = new JTextArea();
        chatArea.setEditable(false);
        chatArea.setBackground(new Color(240, 248, 255));
        chatArea.setFont(new Font("Arial", Font.PLAIN, 14));
        JScrollPane chatScroll = new JScrollPane(chatArea);

        // Input panel
        JPanel inputPanel = new JPanel(new BorderLayout());
        inputField = new JTextField();
        sendButton = new JButton("Send");
        sendButton.setBackground(new Color(135, 206, 250));
        inputPanel.add(inputField, BorderLayout.CENTER);
        inputPanel.add(sendButton, BorderLayout.EAST);

        // Client list panel
        clientListModel = new DefaultListModel<>();
        JList<String> clientList = new JList<>(clientListModel);
        clientList.setBackground(new Color(255, 250, 240));
        clientList.setBorder(BorderFactory.createTitledBorder("Connected Clients"));

        frame.add(chatScroll, BorderLayout.CENTER);
        frame.add(inputPanel, BorderLayout.SOUTH);
        frame.add(new JScrollPane(clientList), BorderLayout.EAST);

        // Menu bar
        JMenuBar menuBar = new JMenuBar();
        JMenu fileMenu = new JMenu("File");
        JMenuItem exitItem = new JMenuItem("Exit");
        exitItem.addActionListener(e -> System.exit(0));
        fileMenu.add(exitItem);
        menuBar.add(fileMenu);
        frame.setJMenuBar(menuBar);

        // Send button action
        sendButton.addActionListener(e -> sendAdminMessage());
        inputField.addActionListener(e -> sendAdminMessage());

        frame.setVisible(true);

        // Start server thread
        new Thread(this::startServer).start();
    }

    private void startServer() {
        try (ServerSocket serverSocket = new ServerSocket(PORT)) {
            appendChat("server: Chat server started...");
            while (true) {
                Socket clientSocket = serverSocket.accept();
                ClientHandler handler = new ClientHandler(clientSocket);
                clients.add(handler);
                handler.start();
                clientListModel.addElement(clientSocket.toString());
                appendChat("server: New client connected " + clientSocket);
            }
        } catch (IOException e) {
            appendChat("server: Error starting server.");
            e.printStackTrace();
        }
    }

    private void sendAdminMessage() {
        String msg = inputField.getText().trim();
        if (!msg.isEmpty()) {
            appendChat("server: " + msg);
            broadcast("server: " + msg, null);
            inputField.setText("");
        }
    }

    private void appendChat(String message) {
        SwingUtilities.invokeLater(() -> chatArea.append(message + "\n"));
    }

    private void broadcast(String message, ClientHandler sender) {
        synchronized (clients) {
            for (ClientHandler client : clients) {
                if (client != sender) {
                    client.sendMessage(message);
                }
            }
        }
    }

    private class ClientHandler extends Thread {
        private Socket socket;
        private PrintWriter out;
        private BufferedReader in;
        private String name;

        public ClientHandler(Socket socket) {
            this.socket = socket;
        }

        public void run() {
            try {
                in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                out = new PrintWriter(socket.getOutputStream(), true);

                out.println("Enter your name:");
                name = in.readLine();
                appendChat("server: " + name + " joined.");
                broadcast("server: " + name + " has joined the chat.", this);

                String message;
                while ((message = in.readLine()) != null) {
                    String formatted = "client(" + name + "): " + message;
                    appendChat(formatted);
                    broadcast(formatted, this);
                }
            } catch (IOException e) {
                appendChat("server: " + name + " disconnected.");
            } finally {
                try { socket.close(); } catch (IOException ignored) {}
                clients.remove(this);
                clientListModel.removeElement(socket.toString());
                broadcast("server: " + name + " has left the chat.", this);
            }
        }

        public void sendMessage(String message) {
            out.println(message);
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(ChatServer::new);
    }
}
