package dev;

import javax.swing.*;
import java.awt.*;
import java.util.prefs.Preferences;

/** Start screen: choose host/join, name, mode and options, with a controls overview. */
public final class StartMenu {

    public static final int MAX_BOTS = 8;
    private static final int MAX_NAME = 16;
    private static final Preferences PREFS = Preferences.userNodeForPackage(StartMenu.class);

    private StartMenu() {
    }

    public record Config(boolean host, String name, String address, GameMode mode, int bots, boolean fog) {

        /** Returns a message describing what is wrong, or null if the config can be started. */
        public String validate() {
            if (name == null || !name.matches("[A-Za-z0-9 _.-]{1," + MAX_NAME + "}")) {
                return "Name must be 1-" + MAX_NAME + " letters, digits, space, _ . or -";
            }
            if (!host && (address == null || address.isBlank() || address.contains(" "))) {
                return "Enter the IP address or hostname of the host";
            }
            if (bots < 0 || bots > MAX_BOTS) {
                return "Bots must be between 0 and " + MAX_BOTS;
            }
            return null;
        }

        public String summary() {
            if (!host) return "Join " + address.trim() + " as " + name;
            String botText = bots == 0 ? "no bots" : bots + (bots == 1 ? " bot" : " bots");
            return "Host " + (mode == GameMode.BOMB_DEFUSAL ? "Bomb Defusal" : "Deathmatch")
                    + " as " + name + " with " + botText + ", fog of war " + (fog ? "on" : "off");
        }
    }

    /** Shows the menu and blocks until the player starts or quits. Returns null on quit. */
    public static Config show() {
        Config[] result = new Config[1];

        JDialog dialog = new JDialog((Frame) null, "Java Strike Zero", true);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);

        JTextField name = new JTextField(PREFS.get("name", defaultName()), 14);
        JRadioButton host = new JRadioButton("Host a game", PREFS.getBoolean("host", true));
        JRadioButton join = new JRadioButton("Join a game", !host.isSelected());
        ButtonGroup role = new ButtonGroup();
        role.add(host);
        role.add(join);
        JTextField address = new JTextField(PREFS.get("address", "localhost"), 14);

        JComboBox<String> mode = new JComboBox<>(new String[]{"Deathmatch", "Bomb Defusal"});
        mode.setSelectedIndex(PREFS.getInt("mode", 0));
        JLabel modeInfo = new JLabel();
        JSpinner bots = new JSpinner(new SpinnerNumberModel(PREFS.getInt("bots", 0), 0, MAX_BOTS, 1));
        JCheckBox fog = new JCheckBox("Fog of war (walls block your view, 300px range)", PREFS.getBoolean("fog", false));

        JLabel summary = new JLabel();
        summary.setFont(summary.getFont().deriveFont(Font.BOLD));
        JLabel error = new JLabel(" ");
        error.setForeground(new Color(190, 40, 40));

        Runnable refresh = () -> {
            boolean hosting = host.isSelected();
            address.setEnabled(!hosting);
            mode.setEnabled(hosting);
            bots.setEnabled(hosting);
            fog.setEnabled(hosting);
            modeInfo.setText(mode.getSelectedIndex() == 0
                    ? "<html>Free-for-all for 60 seconds. Most kills wins.</html>"
                    : "<html>Terrorists plant the bomb on site A, counter-terrorists stop them.<br>"
                    + "Teams are assigned each round. Needs 2+ players or bots.</html>");
            Config c = read(host, name, address, mode, bots, fog);
            error.setText(c.validate() == null ? " " : c.validate());
            summary.setText(c.summary());
        };

        JButton start = new JButton("Start");
        start.addActionListener(e -> {
            Config c = read(host, name, address, mode, bots, fog);
            if (c.validate() != null) return;
            PREFS.put("name", c.name());
            PREFS.putBoolean("host", c.host());
            PREFS.put("address", c.address());
            PREFS.putInt("mode", mode.getSelectedIndex());
            PREFS.putInt("bots", c.bots());
            PREFS.putBoolean("fog", fog.isSelected());
            result[0] = c;
            dialog.dispose();
        });
        JButton quit = new JButton("Quit");
        quit.addActionListener(e -> dialog.dispose());
        dialog.getRootPane().setDefaultButton(start);

        javax.swing.event.DocumentListener docs = new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) { refresh.run(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { refresh.run(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { refresh.run(); }
        };
        name.getDocument().addDocumentListener(docs);
        address.getDocument().addDocumentListener(docs);
        host.addActionListener(e -> refresh.run());
        join.addActionListener(e -> refresh.run());
        mode.addActionListener(e -> refresh.run());
        bots.addChangeListener(e -> refresh.run());
        fog.addActionListener(e -> refresh.run());

        JPanel root = new JPanel();
        root.setLayout(new BoxLayout(root, BoxLayout.Y_AXIS));
        root.setBorder(BorderFactory.createEmptyBorder(14, 16, 12, 16));

        JLabel title = new JLabel("JAVA STRIKE ZERO");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 24f));
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        root.add(title);
        root.add(Box.createVerticalStrut(10));

        root.add(section("Player", row("Name", name)));
        root.add(section("Connection", row(host, join), row("Host address", address)));
        root.add(section("Game", row("Mode", mode), modeInfo, row("Bots", bots), fog));
        root.add(section("Controls", new JLabel("<html>"
                + "<b>WASD</b> move &nbsp; <b>Mouse</b> aim &nbsp; <b>Left click</b> shoot<br>"
                + "<b>E</b> plant / defuse (Bomb Defusal) &nbsp; <b>ESC</b> quit<br>"
                + "Host only: <b>B</b> add a bot &nbsp; <b>F</b> toggle fog &nbsp; <b>F5</b> restart match"
                + "</html>")));

        root.add(Box.createVerticalStrut(6));
        left(summary);
        root.add(summary);
        left(error);
        root.add(error);
        root.add(Box.createVerticalStrut(6));

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.add(quit);
        buttons.add(start);
        left(buttons);
        root.add(buttons);

        refresh.run();
        dialog.setContentPane(root);
        dialog.pack();
        dialog.setResizable(false);
        dialog.setLocationRelativeTo(null);
        dialog.setVisible(true);
        return result[0];
    }

    private static Config read(JRadioButton host, JTextField name, JTextField address,
                               JComboBox<String> mode, JSpinner bots, JCheckBox fog) {
        return new Config(host.isSelected(), name.getText().trim(), address.getText().trim(),
                mode.getSelectedIndex() == 1 ? GameMode.BOMB_DEFUSAL : GameMode.DEATHMATCH,
                (Integer) bots.getValue(), fog.isSelected());
    }

    private static String defaultName() {
        String user = System.getProperty("user.name", "player").replaceAll("[^A-Za-z0-9 _.-]", "");
        return user.isEmpty() ? "player" : user.substring(0, Math.min(MAX_NAME, user.length()));
    }

    private static JPanel section(String title, JComponent... rows) {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBorder(BorderFactory.createTitledBorder(title));
        for (JComponent r : rows) {
            left(r);
            p.add(r);
        }
        left(p);
        return p;
    }

    private static JPanel row(String label, JComponent field) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        JLabel l = new JLabel(label);
        l.setPreferredSize(new Dimension(90, l.getPreferredSize().height));
        p.add(l);
        p.add(field);
        return p;
    }

    private static JPanel row(JComponent... fields) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        for (JComponent f : fields) p.add(f);
        return p;
    }

    private static void left(JComponent c) {
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
    }
}
