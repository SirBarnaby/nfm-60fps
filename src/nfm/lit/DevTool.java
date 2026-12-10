package nfm.lit;
import javax.swing.*;

import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import nfm.lit.features.customgame.CustomGame;

/**
 * Developer console for Need For Madness
 *
 * @author oteek
 */
public class DevTool {
    private JFrame frame;
    private JTextArea textArea;
    private JTextField inputField;
    private List<String> commandHistory;
    private int historyIndex;

    public boolean godmode = false;
    public boolean debugstat = false;
    public int oldclrad;

    private Map<String, String> commandDescriptions; // for help command

    private static boolean windowsLook;

    /**
     * The console is the only Swing window, so Swing's Windows look is set up
     * when it first opens rather than at every start (about 75 ms).
     */
    private static synchronized void useWindowsLook() {
        if (windowsLook) {
            return;
        }
        windowsLook = true;
        try {
            javax.swing.UIManager.setLookAndFeel(javax.swing.UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ex) {
            fallk.logmaster.HLogger.warn("Could not set up the Windows look: " + ex);
        }
    }

    public DevTool(CheckPoints checkpoints, Madness madness[], ContO conto[], ContO conto1[], GameUi xt) {
        commandHistory = new ArrayList<>();
        historyIndex = -1;

        commandDescriptions = new HashMap<>();
        populateCommandDescriptions();

        useWindowsLook();
        frame = new JFrame("DevTool");
        textArea = new JTextArea();
        inputField = new JTextField();

        textArea.setEditable(false);
        textArea.setLineWrap(true);

        inputField.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                String command = inputField.getText();
                executeCommand(command, checkpoints, madness, conto, conto1, xt);
                if (!command.trim().isEmpty()) {
                    commandHistory.add(command);
                    historyIndex = commandHistory.size();
                }
                inputField.setText("");
            }
        });

        inputField.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_UP) {
                    if (historyIndex > 0) {
                        historyIndex--;
                        inputField.setText(commandHistory.get(historyIndex));
                    } else if (historyIndex == 0) {
                        inputField.setText(commandHistory.get(historyIndex));
                    }
                } else if (e.getKeyCode() == KeyEvent.VK_DOWN) {
                    if (historyIndex < commandHistory.size() - 1) {
                        historyIndex++;
                        inputField.setText(commandHistory.get(historyIndex));
                    } else if (historyIndex == commandHistory.size() - 1) {
                        inputField.setText("");
                    }
                }
            }
        });

        frame.setLayout(new BorderLayout());
        frame.add(new JScrollPane(textArea), BorderLayout.CENTER);
        frame.add(inputField, BorderLayout.SOUTH);

        frame.setSize(600, 400);
        frame.setDefaultCloseOperation(JFrame.HIDE_ON_CLOSE);
    }

    public void showConsole() {
        frame.setVisible(true);
    }

    /**
     * A device named on the console: its number in "sound devices", part of
     * its name, or the word for none (default, off), which gives null.
     */
    private static String deviceArg(String arg, String none) {
        if (arg.equalsIgnoreCase(none)) {
            return null;
        }
        java.util.List<String> devices = GameSparker.soundDevices();
        try {
            int n = Integer.parseInt(arg);
            if (n >= 1 && n <= devices.size()) {
                return devices.get(n - 1);
            }
        } catch (NumberFormatException ex) {
            // a name, or part of one
        }
        String found = nfm.lit.audio.Sound3D.match(arg, devices);
        return found != null ? found : arg;
    }

    public void print(String s) {
        textArea.append(s + "\n");
    }

    private void executeCommand(String command, CheckPoints checkpoints, Madness madness[], ContO conto[], ContO conto1[], GameUi xt) {
        textArea.append("> " + command + "\n");

        String[] parts = command.split(" ");
        String commandName = parts[0];
        String[] args = Arrays.copyOfRange(parts, 1, parts.length);

        switch (commandName) {
            case "nplayers":
                if (args.length == 1) {
                    try {
                        int nplayers = Integer.parseInt(args[0]);
                        if (GameSparker.gameStateID > 1) {
                            if ((nplayers >= 1 && nplayers <= 51)) {
                                //GameFacts.numberOfPlayers = nplayers;
                                xt.nplayers_debug = true;
                                xt.nplayers_override = nplayers;
                                print("Numbers of players set to " + nplayers + ", overriden for all stages.");
                            } else if (nplayers == 0) {
                                xt.nplayers_debug = false;
                                print("Number of players are now determined by stage\n(GameUi, public void carspergame)");
                            } else {
                                print("Invalid player number.");
                            }
                        } else {
                            print("This command only works in menus and before stage select.");
                        }
                    } catch (NumberFormatException e) {
                        print("Invalid number of players.\n");
                    }
                } else {
                    print("nplayers is " + GameFacts.numberOfPlayers + "\nUsage: nplayers <0-51>");
                }
                break;
            case "fix":
                if (args.length == 1) {
                    try {
                        int n = Integer.parseInt(args[0]);
                        if (GameSparker.gameStateID == 0) {
                            madness[n].devFixCar();
                            print("Car " + n + " fixed");
                        } else {
                            print("This command only works in game.");
                        }
                    } catch (NumberFormatException e) {
                        print("Invalid argument.");
                    }
                } else {
                    print("Usage: fix <n>");
                }
                break;
            case "god":
                if (GameSparker.gameStateID == 0) {
                    if (!godmode) {
                        oldclrad = madness[0].stat.clrad;
                        madness[0].stat.clrad = 0;
                        print("Godmode ON");
                        godmode = true;
                    } else {
                        madness[0].stat.clrad = oldclrad;
                        print("Godmode OFF");
                        godmode = false;
                    }
                } else {
                    print("This command only works in game.");
                }
                break;
            case "spectate":
                if (args.length == 1) {
                    try {
                        int n = Integer.parseInt(args[0]);
                        if (GameSparker.gameStateID == 0) {
                            if (n > 0 && n < GameFacts.numberOfPlayers) {
                                xt.spectate = n;
                                print("Spectating [AI]" + xt.names[xt.sc[n]]);
                            } else if (n == 0) {
                                xt.spectate = n;
                                print("Spectating [Player]" + xt.names[xt.sc[n]]);
                            } else {
                                print("Invalid player ID.");
                            }
                        } else {
                            print("This command only works in game.");
                        }
                    } catch (NumberFormatException e) {
                        print("Invalid argument.");
                    }
                } else {
                    print("Usage: spectate <n>");
                }
                break;
            case "debug":
                if (!debugstat) {
                    xt.debugmode = true;
                    print("Debug mode enabled.");
                    debugstat = true;
                } else {
                    xt.debugmode = false;
                    print("Debug mode disabled.");
                    debugstat = false;
                }
                break;
            case "unlockall":
                xt.unlockAllAsked = true;
                print("Every stage and car is unlocked (saved), from the next main menu frame."
                        + " On the main menu, typing " + GameSparker.CHEAT_UNLOCK + " does the same.");
                break;
            case "unlocked":
                if (args.length == 1) {
                    try {
                        int n = Integer.parseInt(args[0]);
                        xt.unlocked = n;
                        print("GameUi.unlocked set to " + n);
                    } catch (NumberFormatException e) {
                        print("Invalid argument.");
                    }
                } else {
                    print("GameUi.unlocked is " + xt.unlocked + "\nUsage: unlocked <n>");
                }
                break;
            case "fase":
                if (args.length == 1) {
                    try {
                        int n = Integer.parseInt(args[0]);
                        xt.fase = Phase.valueOfValue(n);
                        print("Set GameUi.fase to " + n);
                    } catch (NumberFormatException e) {
                        print("Invalid argument.");
                    }
                } else {
                    print("fase: " + xt.fase.toString());
                }
                break;
            case "spawn_ai":
                if (GameSparker.gameStateID == 0) {

                    int n = GameFacts.numberOfPlayers + 1;

                    conto[n] = new ContO(conto1[xt.sc[n]], 0, 250 - conto1[xt.sc[n]].grat, -760 + ((n / 3) * 760), 0);
                    madness[n].reseto(xt.sc[n], conto[n], checkpoints);
                    print("Spawned " + xt.names[xt.sc[n]]);
                } else {
                    print("This command only works in game.");
                }
                break;
            case "nfm":
                if (args.length == 1) {
                    try {
                        int n = Integer.parseInt(args[0]);
                        if (GameSparker.gameStateID == 10) {
                            if ((n >= 1 && n <= 3)) {
                                xt.nfmmode = n;
                                if (n < 2) {
                                    print("Need For Madness " + n);
                                } else {
                                    print("Freeplay mode");
                                }
                            } else {
                                print("Prevented from creating a paradox.");
                            }
                        } else {
                            print("This command only works in main menu.");
                        }
                    } catch (NumberFormatException e) {
                        print("Invalid argument.");
                    }
                } else {
                    print("Usage: nfm <n>");
                }
                break;
            case "map":
                if (args.length == 1) {
                    try {
                        String path = args[0];
                        xt.nfmmode = 3;
                        print("Loading stage from: " + path + ".txt");
                        GameSparker.loadStageCus = path;    //idk
                        checkpoints.stage = -1;
                        if (GameSparker.gameStateID == 0) {
                            xt.fase = Phase.LOADSTAGE2;
                        }
                        if (GameSparker.gameStateID == 1 || GameSparker.gameStateID == 3) {
                            xt.fase = Phase.LOADSTAGE;
                        }
                    } catch (NumberFormatException e) {
                        print("Invalid argument.");
                    }
                } else {
                    print("Usage: map <dir to .txt>");
                }
                break;
            case "stagesubdir":
                if (args.length == 1) {
                    try {
                        String sub = args[0];
                            GameSparker.stageSubDir = sub + "/";    //idk
                            xt.nfmmode = 3;
                            print("Set stage subdir to " + sub);
                    } catch (NumberFormatException e) {
                        print("Invalid argument.");
                    }
                } else {
                    print("Usage: stagesubdir <subdir>");
                }
                break;
            case "status":
                print("Game State: " + GameSparker.gameState);
                break;
            case "connect":
                if (args.length == 1) {
                    String sub = args[0];
                    try {
                        // Allow localhost, domains, and IPs
                        String regex = "^([a-zA-Z0-9.-]+):(\\d{1,5})$";
                        Pattern pattern = Pattern.compile(regex);
                        Matcher matcher = pattern.matcher(sub);
            
                        if (matcher.matches()) {
                            String host = matcher.group(1);
                            int port = Integer.parseInt(matcher.group(2));
            
                            if (port >= 0 && port <= 65535) {
                                print("Connecting to " + host + " on port " + port + "...");
            
                                try {
                                    xt.socket = new Socket(host, port);
                                    print("Connected to the server");
            
                                    xt.serverResponse = new BufferedReader(new InputStreamReader(xt.socket.getInputStream()));
                                    String message = xt.serverResponse.readLine();
                                    print("Server says: " + message);
            
                                } catch (java.net.ConnectException e) {
                                    print("Connection refused: " + e.getMessage());
                                } catch (IOException e) {
                                    print("An error occurred:\n" + e.toString());
                                } finally {
                                    try {
                                        if (xt.serverResponse != null) xt.serverResponse.close();
                                        if (xt.socket != null) xt.socket.close();
                                    } catch (IOException e) {
                                        print("An error occurred while closing connection:\n" + e.toString());
                                    }
                                }
            
                            } else {
                                print("Port must be between 0 and 65535.");
                            }
                        } else {
                            print("Invalid host:port format.");
                        }
                    } catch (NumberFormatException e) {
                        print("Invalid port number.");
                    }
                } else {
                    print("Usage: connect <host:port>");
                }
                break;
            case "fps":
                if (args.length == 2 && args[0].equalsIgnoreCase("battery")) {
                    Integer cap = GameSparker.parseFpsLimit(args[1]);
                    if (cap != null && cap != GameSparker.FPS_MATCH_DISPLAY && cap != GameSparker.FPS_VRR && GameSparker.setBatteryFps(cap)) {
                        print("On battery frames are held to " + GameSparker.describeBatteryFps() + " (saved).");
                    } else {
                        print("Usage: fps battery <off|" + GameSparker.FPS_MIN + "-" + GameSparker.FPS_MAX + ">");
                    }
                } else if (args.length == 1) {
                    Integer limit = GameSparker.parseFpsLimit(args[0]);
                    if (limit != null && GameSparker.setFpsLimit(limit)) {
                        print("Frame rate limit set to " + GameSparker.describeFpsLimit() + " (saved).");
                    } else {
                        print("Usage: fps <auto|vrr|unlimited|" + GameSparker.FPS_MIN + "-" + GameSparker.FPS_MAX + ">");
                    }
                } else {
                    print("Frame rate limit is " + GameSparker.describeFpsLimit() + "; on battery "
                            + GameSparker.describeBatteryFps() + ".\nUsage: fps <auto|vrr|unlimited|" + GameSparker.FPS_MIN
                            + "-" + GameSparker.FPS_MAX + ">, fps battery <off|" + GameSparker.FPS_MIN + "-"
                            + GameSparker.FPS_MAX + ">");
                }
                break;
            case "runahead":
                if (args.length == 1 && (args[0].equalsIgnoreCase("on") || args[0].equalsIgnoreCase("off"))) {
                    GameSparker.setRunAhead(args[0].equalsIgnoreCase("on"));
                    print("Run-ahead " + (GameSparker.isRunAhead() ? "on" : "off") + " (saved).");
                } else {
                    print("Run-ahead is " + (GameSparker.isRunAhead() ? "on" : "off") + ".\nUsage: runahead <on|off>");
                }
                break;
            case "keys": {
                int action = args.length >= 2 ? KeyBindings.parseAction(args[0]) : KeyBindings.NONE;
                if (args.length == 1 && args[0].equalsIgnoreCase("reset")) {
                    KeyBindings.reset();
                    print("Keys back to the game's own (saved).\n" + KeyBindings.describe());
                } else if (action != KeyBindings.NONE && args.length <= 3) {
                    StringBuilder said = new StringBuilder();
                    for (int slot = 0; slot < args.length - 1; slot++) {
                        int key = KeyBindings.parse(args[slot + 1]);
                        if (key < 0 || key != 0 && KeyBindings.reserved(key)) {
                            said.append("Not a key that can be given: ").append(args[slot + 1]).append(".\n");
                            continue;
                        }
                        int from = KeyBindings.bind(action, slot, key);
                        if (from != KeyBindings.NONE) {
                            said.append(KeyBindings.name(key)).append(" taken from ").append(KeyBindings.label(from))
                                    .append(".\n");
                        }
                    }
                    print(said + KeyBindings.label(action) + ": " + KeyBindings.name(KeyBindings.key(action, 0)) + ", "
                            + KeyBindings.name(KeyBindings.key(action, 1)) + " (saved).");
                } else {
                    print(KeyBindings.describe() + "\nUsage: keys <action> <key> [second key], keys reset");
                }
                break;
            }
            case "vsync": {
                Integer mode = args.length == 1 ? GameSparker.parseVsync(args[0]) : null;
                if (mode != null) {
                    GameSparker.setVsync(mode);
                    print("VSync " + GameSparker.describeVsync() + " (saved).");
                } else {
                    print("VSync is " + GameSparker.describeVsync() + ".\nUsage: vsync <auto|on|off>");
                }
                break;
            }
            case "overlay": {
                String a = args.length == 1 ? args[0].toLowerCase(java.util.Locale.ROOT) : "";
                String[] corners = {"off", "topleft", "topright", "bottomleft", "bottomright"};
                int corner = java.util.Arrays.asList(corners).indexOf(a);
                if (a.equals("on") || a.equals("all")) {
                    PerfOverlay.setCorner(PerfOverlay.corner() == PerfOverlay.OFF ? PerfOverlay.TOP_LEFT
                            : PerfOverlay.corner());
                    if (a.equals("all")) {
                        PerfOverlay.setReadouts(PerfOverlay.ALL);
                    }
                    print("Performance overlay " + PerfOverlay.describe() + " (saved).");
                } else if (corner >= 0) {
                    PerfOverlay.setCorner(corner);
                    print("Performance overlay " + PerfOverlay.describe() + " (saved).");
                } else {
                    print("Performance overlay: " + PerfOverlay.describe()
                            + ".\nUsage: overlay <on|all|off|topleft|topright|bottomleft|bottomright>");
                }
                break;
            }
            case "effects":
                if (args.length == 2 && args[0].equalsIgnoreCase("smooth")
                        && (args[1].equalsIgnoreCase("on") || args[1].equalsIgnoreCase("off"))) {
                    GameSparker.setSmoothEffects(args[1].equalsIgnoreCase("on"));
                    print("Smooth effects " + (GameSparker.isSmoothEffects() ? "on" : "off") + " (saved).");
                } else {
                    print("Smooth effects are " + (GameSparker.isSmoothEffects() ? "on" : "off")
                            + ".\nUsage: effects smooth <on|off>");
                }
                break;
            case "extras":
                if (args.length == 1 && nfm.lit.features.FeatureSettings.presetNamed(args[0]) >= 0) {
                    int preset = nfm.lit.features.FeatureSettings.presetNamed(args[0]);
                    nfm.lit.features.FeatureSettings.preset(preset, true);
                    print("Extras set to " + nfm.lit.features.FeatureSettings.presetName(preset)
                            + " (saved); race extras start with the next race.");
                } else if (args.length == 2 && nfm.lit.features.FeatureSettings.set(args[0], args[1])) {
                    print(args[0] + " set to " + nfm.lit.features.FeatureSettings.find(args[0])
                            .name(nfm.lit.features.FeatureSettings.get(args[0])) + " (saved).");
                } else {
                    print(nfm.lit.features.FeatureSettings.describe()
                            + "Usage: extras <classic|lit|everything> or extras <switch> <on|off|value>; race extras start"
                            + " with the next race.");
                }
                break;
            case "renderer":
                if (args.length == 1 && (args[0].equalsIgnoreCase("gpu") || args[0].equalsIgnoreCase("software"))) {
                    GameSparker.setGpuRenderer(args[0].equalsIgnoreCase("gpu"));
                    print("Renderer set to " + (GameSparker.isGpuRenderer() ? "gpu" : "software") + " (saved).");
                } else {
                    print("Renderer is " + GameSparker.describeRenderer() + ".\nUsage: renderer <gpu|software>");
                }
                break;
            case "msaa": {
                int samples = args.length == 1 ? GameSparker.parseMultisample(args[0]) : 0;
                if (samples != 0) {
                    GameSparker.setMultisample(samples);
                    print("MSAA " + GameSparker.describeMultisample() + " (saved).");
                } else {
                    print("MSAA is " + GameSparker.describeMultisample() + ".\nUsage: msaa <off|2|4|8|16>");
                }
                break;
            }
            case "mods":
                if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
                    print(GameSparker.reloadMods());
                } else {
                    print(GameSparker.describeMods() + "\nUsage: mods, mods reload");
                }
                break;
            case "ssaa": {
                int factor = args.length == 1 ? GameSparker.parseSupersample(args[0]) : 0;
                if (factor != 0) {
                    GameSparker.setSupersample(factor);
                    print("Supersampling " + GameSparker.describeSupersample() + " (saved).");
                } else {
                    print("Supersampling is " + GameSparker.describeSupersample() + ".\nUsage: ssaa <off|2x|4x|8x>");
                }
                break;
            }
            case "dynres": {
                int lowest = args.length == 1 ? GameSparker.parseDynamicResolution(args[0]) : -1;
                if (lowest >= 0 && GameSparker.setDynamicResolution(lowest)) {
                    print("Dynamic resolution " + GameSparker.describeDynamicResolution() + " (saved).");
                } else {
                    print("Dynamic resolution is " + GameSparker.describeDynamicResolution() + ".\nUsage: dynres <on|off|"
                            + GameSparker.DYNAMIC_RESOLUTION_MIN + "-100>");
                }
                break;
            }
            case "sound": {
                Boolean on = args.length == 1 ? GameSparker.parseSound(args[0]) : null;
                if (args.length == 2 && args[0].equalsIgnoreCase("mono")
                        && (args[1].equalsIgnoreCase("on") || args[1].equalsIgnoreCase("off"))) {
                    GameSparker.setMono(args[1].equalsIgnoreCase("on"));
                    print("Mono " + args[1].toLowerCase(java.util.Locale.ROOT) + " (saved).");
                } else if (args.length == 2 && (args[0].equalsIgnoreCase("occlusion") || args[0].equalsIgnoreCase("paths")
                        || args[0].equalsIgnoreCase("reverb"))
                        && (args[1].equalsIgnoreCase("on") || args[1].equalsIgnoreCase("off"))) {
                    boolean set = args[1].equalsIgnoreCase("on");
                    switch (args[0].toLowerCase(java.util.Locale.ROOT)) {
                        case "occlusion" -> GameSparker.setOcclusion(set);
                        case "paths" -> GameSparker.setSoundPaths(set);
                        default -> GameSparker.setReverb(set);
                    }
                    print("Sound: " + GameSparker.describeAudioEffects() + " (saved).");
                } else if (args.length == 2 && args[0].equalsIgnoreCase("hdr")
                        && args[1].toLowerCase(java.util.Locale.ROOT).matches("off|0|6|12|18|24")) {
                    GameSparker.setHdrAudio(args[1].equalsIgnoreCase("off") ? 0 : Integer.parseInt(args[1]));
                    print("Sound: " + GameSparker.describeAudioEffects() + " (saved).");
                } else if (args.length == 1 && args[0].equalsIgnoreCase("devices")) {
                    java.util.List<String> devices = GameSparker.soundDevices();
                    StringBuilder b = new StringBuilder(devices.isEmpty() ? "No output devices listed." : "Output devices:");
                    for (int i = 0; i < devices.size(); i++) {
                        b.append("\n ").append(i + 1).append(". ").append(devices.get(i));
                    }
                    print(b + "\n" + GameSparker.describeSpeakers() + ".");
                } else if (args.length >= 2 && (args[0].equalsIgnoreCase("speaker") || args[0].equalsIgnoreCase("second"))
                        && !(args[0].equalsIgnoreCase("second") && args[1].equalsIgnoreCase("plays"))) {
                    String name = deviceArg(args[1], args[0].equalsIgnoreCase("speaker") ? "default" : "off");
                    if (args[0].equalsIgnoreCase("speaker")) {
                        GameSparker.setSpeaker(name);
                    } else {
                        GameSparker.setSecondSpeaker(name);
                    }
                    print("Sound: " + GameSparker.describeSpeakers() + " (saved).");
                } else if (args.length == 3 && args[0].equalsIgnoreCase("second") && args[1].equalsIgnoreCase("plays")
                        && args[2].toLowerCase(java.util.Locale.ROOT).matches("all|events")) {
                    GameSparker.setSecondPlaysClicks(args[2].equalsIgnoreCase("all"));
                    print("Sound: " + GameSparker.describeSpeakers() + " (saved).");
                } else if (on != null) {
                    GameSparker.setNewSound(on);
                    print("Sound set to " + (on ? "3d" : "classic") + " (saved).");
                } else {
                    print("Sound is " + GameSparker.describeSound() + "; " + GameSparker.describeAudioEffects()
                            + ".\nUsage: sound <3d|classic>, sound mono <on|off>, sound <occlusion|paths|reverb> <on|off>,"
                            + " sound hdr <off|6|12|18|24>, sound devices, sound speaker <default|n>,"
                            + " sound second <off|n>, sound second plays <all|events>");
                }
                break;
            }
            case "volume": {
                int bus = args.length == 2 ? GameSparker.parseBus(args[0]) : -1;
                int percent = -1;
                if (bus >= 0) {
                    try {
                        percent = Integer.parseInt(args[1]);
                    } catch (NumberFormatException ex) {
                        percent = -1;
                    }
                }
                if (percent >= 0 && percent <= 100) {
                    GameSparker.setVolume(bus, percent);
                    print("Volume " + args[0].toLowerCase(java.util.Locale.ROOT) + " " + percent + " (saved).");
                } else {
                    print("Volume: " + GameSparker.describeVolumes()
                            + ".\nUsage: volume <master|engines|effects|music|interface> <0-100>");
                }
                break;
            }
            case "music": {
                int percent = -1;
                if (args.length == 2 && args[0].equalsIgnoreCase("separation")) {
                    try {
                        percent = Integer.parseInt(args[1]);
                    } catch (NumberFormatException ex) {
                        percent = -1;
                    }
                }
                if (percent >= 0 && percent <= 200) {
                    GameSparker.setMusicSeparation(percent);
                    print("Music stereo separation set to " + percent + "% (saved).");
                } else {
                    print("Music: " + GameSparker.describeMusic() + ".\nUsage: music separation <0-200>");
                }
                break;
            }
            case "hdr": {
                int mode = args.length == 1 ? GameSparker.parseHdr(args[0]) : -1;
                boolean white = args.length == 2 && args[0].equalsIgnoreCase("white");
                boolean peak = args.length == 2 && args[0].equalsIgnoreCase("peak");
                int nits = white ? GameSparker.parseNits(args[1], nfm.lit.gpu.GpuDisplay.PAPER_WHITE_MIN,
                        nfm.lit.gpu.GpuDisplay.PAPER_WHITE_MAX)
                        : peak ? GameSparker.parseNits(args[1], nfm.lit.gpu.GpuDisplay.PEAK_MIN,
                        nfm.lit.gpu.GpuDisplay.PEAK_MAX) : -1;
                if (mode == nfm.lit.gpu.GpuDisplay.HDR_OFF || mode == nfm.lit.gpu.GpuDisplay.HDR_AUTO) {
                    GameSparker.setHdr(mode);
                    print("HDR " + GameSparker.describeHdr() + " (saved).");
                } else if (nits >= 0) {
                    if (white) {
                        GameSparker.setPaperWhite(nits);
                    } else {
                        GameSparker.setPeak(nits);
                    }
                    print("HDR " + GameSparker.describeHdr() + " (saved; shown from the next frame).");
                } else {
                    print("HDR is " + GameSparker.describeHdr() + ".\nUsage: hdr <auto|off>, hdr white <auto|"
                            + nfm.lit.gpu.GpuDisplay.PAPER_WHITE_MIN + "-" + nfm.lit.gpu.GpuDisplay.PAPER_WHITE_MAX
                            + ">, hdr peak <auto|" + nfm.lit.gpu.GpuDisplay.PEAK_MIN + "-"
                            + nfm.lit.gpu.GpuDisplay.PEAK_MAX + ">");
                }
                break;
            }
            case "camera":
                if (args.length == 1 && args[0].equalsIgnoreCase("classic")) {
                    GameSparker.setCameraFov(100);
                    GameSparker.setCameraDistance(100);
                    GameSparker.setCameraHeight(100);
                    GameSparker.setCameraSmoothing(ChaseCamera.SMOOTHING_OFF);
                    print(ChaseCamera.describe() + " (saved)");
                } else if (args.length == 2 && args[1].matches("\\d{1,3}")
                        && args[0].toLowerCase(java.util.Locale.ROOT).matches("fov|distance|height")) {
                    int v = Integer.parseInt(args[1]);
                    switch (args[0].toLowerCase(java.util.Locale.ROOT)) {
                        case "fov" -> GameSparker.setCameraFov(v);
                        case "distance" -> GameSparker.setCameraDistance(v);
                        default -> GameSparker.setCameraHeight(v);
                    }
                    print(ChaseCamera.describe() + " (saved)");
                } else if (args.length == 2 && args[0].equalsIgnoreCase("smoothing")
                        && ChaseCamera.smoothingNamed(args[1]) >= 0) {
                    GameSparker.setCameraSmoothing(ChaseCamera.smoothingNamed(args[1]));
                    print(ChaseCamera.describe() + " (saved)");
                } else {
                    print(ChaseCamera.describe() + "\nUsage: camera fov <" + ChaseCamera.FOV_MIN + "-"
                            + ChaseCamera.FOV_MAX + ">, camera distance <" + ChaseCamera.SCALE_MIN + "-"
                            + ChaseCamera.SCALE_MAX + ">, camera height <" + ChaseCamera.SCALE_MIN + "-"
                            + ChaseCamera.SCALE_MAX + ">, camera smoothing <off|light|medium|heavy>, camera classic");
                }
                break;
            case "gamepad":
                if (args.length == 1 && (args[0].equalsIgnoreCase("on") || args[0].equalsIgnoreCase("off"))) {
                    GameSparker.setGamepad(args[0].equalsIgnoreCase("on"));
                    print(GameSparker.describeGamepads() + " (saved)");
                } else if (args.length == 2 && args[0].equalsIgnoreCase("rumble")
                        && (args[1].equalsIgnoreCase("on") || args[1].equalsIgnoreCase("off"))) {
                    GameSparker.setRumble(args[1].equalsIgnoreCase("on"));
                    print(GameSparker.describeGamepads() + " (saved)");
                } else if (args.length == 2 && args[0].equalsIgnoreCase("steering")
                        && Gamepads.steeringNamed(args[1]) >= 0) {
                    GameSparker.setStickSteering(Gamepads.steeringNamed(args[1]));
                    print(GameSparker.describeStick() + " (saved)");
                } else if (args.length == 2 && args[0].equalsIgnoreCase("deadzone") && args[1].matches("\\d{1,3}")) {
                    GameSparker.setStickDeadZone(Integer.parseInt(args[1]));
                    print(GameSparker.describeStick() + " (saved)");
                } else if (args.length == 2 && args[0].equalsIgnoreCase("sensitivity")
                        && args[1].matches("\\d{1,3}")) {
                    GameSparker.setStickSensitivity(Integer.parseInt(args[1]));
                    print(GameSparker.describeStick() + " (saved)");
                } else {
                    print(GameSparker.describeGamepads() + "\nUsage: gamepad <on|off>, gamepad rumble <on|off>,"
                            + " gamepad steering <classic|linear|progressive>, gamepad deadzone <"
                            + Gamepads.DEAD_ZONE_MIN + "-" + Gamepads.DEAD_ZONE_MAX + ">, gamepad sensitivity <"
                            + Gamepads.SENSITIVITY_MIN + "-" + Gamepads.SENSITIVITY_MAX + ">");
                }
                break;
            case "split":
                print(split(args));
                break;
            case "custom":
                print(CustomGame.console(args, xt.names));
                break;
            case "clear":
                textArea.setText("");
                break;
            case "help":
                if (args.length == 0) {
                    print("Available commands:");
                    for (String cmd : commandDescriptions.keySet()) {
                        print(cmd);
                    }
                } else if (args.length == 1) {
                    String helpCommand = args[0];
                    if (commandDescriptions.containsKey(helpCommand)) {
                        print(helpCommand + ": " + commandDescriptions.get(helpCommand));
                    } else {
                        print("No help available for unknown command: " + helpCommand);
                    }
                } else {
                    print("Usage: help <command>");
                }
                break;
            default:
                print("Unknown command: " + commandName);
                break;
        }
    }
    
    /** The split command: shows split screen's choices, or changes one (saved as the settings save them). */
    private static String split(String[] args) {
        String usage = "Usage: split view <auto|side|stacked>, split cars <0-" + SplitRace.MAX_RIVALS
                + ">, split sound <one|events|each>, split pad <1|2> <auto|none|1-4>,"
                + " split keys <1|2> <action> <key> [second key], split keys reset";
        String what = args.length > 0 ? args[0].toLowerCase(java.util.Locale.ROOT) : "";
        String to = args.length > 1 ? args[1].toLowerCase(java.util.Locale.ROOT) : "";
        String said = null;
        switch (what) {
            case "view" -> {
                int v = switch (to) {
                    case "auto" -> SplitRace.VIEW_AUTO;
                    case "side" -> SplitRace.VIEW_SIDE;
                    case "stacked" -> SplitRace.VIEW_STACKED;
                    default -> -1;
                };
                if (v >= 0) {
                    SplitRace.view = v;
                    said = "Screen: " + SplitScreens.screenText(v);
                }
            }
            case "cars" -> {
                int n = parse(to);
                if (n >= 0 && n <= SplitRace.MAX_RIVALS) {
                    SplitRace.rivals = n;
                    said = "Computer cars: " + SplitScreens.rivalsText(n);
                }
            }
            case "sound" -> {
                int s = switch (to) {
                    case "one" -> SplitRace.SOUND_ONE;
                    case "events" -> SplitRace.SOUND_EVENTS;
                    case "each" -> SplitRace.SOUND_EACH;
                    default -> -1;
                };
                if (s >= 0) {
                    SplitRace.sound = s;
                    said = "Sound: " + SplitScreens.soundText(s);
                }
            }
            case "pad" -> {
                int player = parse(to) - 1;
                String pad = args.length > 2 ? args[2].toLowerCase(java.util.Locale.ROOT) : "";
                int p = pad.equals("auto") ? SplitRace.PAD_AUTO : pad.equals("none") ? SplitRace.PAD_NONE : parse(pad) - 1;
                if ((player == 0 || player == 1) && p >= SplitRace.PAD_NONE && p < 4) {
                    SplitRace.pads[player] = p;
                    said = "Player " + (player + 1) + "'s controller: " + SplitScreens.padName(p);
                }
            }
            case "keys" -> {
                return splitKeys(args, usage);
            }
            default -> {
                return describeSplit() + "\n" + usage;
            }
        }
        if (said == null) {
            return usage;
        }
        SplitRace.changed = true;
        return said + " (saved).";
    }

    private static String splitKeys(String[] args, String usage) {
        if (args.length == 2 && args[1].equalsIgnoreCase("reset")) {
            SplitKeys.reset();
            return "Split-screen keys back to the game's own (saved).\n" + SplitKeys.describe();
        }
        int player = args.length >= 4 ? parse(args[1]) - 1 : -1;
        int action = player == 0 || player == 1 ? SplitKeys.parseAction(args[2]) : -1;
        if (action < 0 || args.length > 5) {
            return SplitKeys.describe() + "\n" + usage;
        }
        StringBuilder said = new StringBuilder();
        for (int slot = 0; slot < args.length - 3; slot++) {
            int key = SplitKeys.parse(args[slot + 3]);
            if (key < 0 || key != 0 && SplitKeys.reserved(key)) {
                said.append("Not a key that can be given: ").append(args[slot + 3]).append(".\n");
                continue;
            }
            int from = SplitKeys.bind(player, action, slot, key);
            if (from >= 0) {
                said.append(SplitKeys.name(key)).append(" taken from Player ").append((from >> 8) + 1).append("'s ")
                        .append(SplitKeys.label(from & 0xFF)).append(".\n");
            }
        }
        return said + "Player " + (player + 1) + "'s " + SplitKeys.label(action) + ": "
                + SplitKeys.name(SplitKeys.key(player, action, 0)) + ", "
                + SplitKeys.name(SplitKeys.key(player, action, 1)) + " (saved).";
    }

    private static String describeSplit() {
        return "Split screen: " + SplitScreens.screenText(SplitRace.view) + "; computer cars: "
                + SplitScreens.rivalsText(SplitRace.rivals) + "; sound: " + SplitScreens.soundText(SplitRace.sound)
                + "; controllers: " + SplitScreens.padName(SplitRace.pads[0]) + ", "
                + SplitScreens.padName(SplitRace.pads[1]) + ".\n" + SplitKeys.describe();
    }

    /** A whole number, or -1. */
    private static int parse(String word) {
        try {
            return Integer.parseInt(word);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private void populateCommandDescriptions() {
        commandDescriptions.put("nplayers", "Sets the number of players. Usage: nplayers <1-51>");
        commandDescriptions.put("fix", "Fixes a specified car. Usage: fix <n>");
        commandDescriptions.put("spectate", "Spectates a specified car. Usage: spectate <n>");
        commandDescriptions.put("god", "Toggles god mode.");
        commandDescriptions.put("unlocked", "Sets the unlocked value in GameUi. Usage: unlocked <n>");
        commandDescriptions.put("unlockall", "Unlocks every stage and car and saves it, as typing the cheat code on the main menu does.");
        commandDescriptions.put("fase", "Sets the game state (phase). Usage: fase <n>");
        commandDescriptions.put("nfm", "Sets the NFM mode. Usage: nfm <n>");
        commandDescriptions.put("map", "Loads a stage from the specified path. Usage: map <path-to-.txt>");
        commandDescriptions.put("stagesubdir", "Sets the stage subdirectory. Usage: stagesubdir <subdir>");
        commandDescriptions.put("status", "Displays the current game state.");
        commandDescriptions.put("hdr", "HDR output on a monitor that has HDR turned on in Windows: the game looks as it does in SDR, at the brightness Windows shows SDR white at, and flames, lamps, sparks, stars and lightning shine brighter than white, rolling off smoothly into the display's peak. hdr white sets how bright the game's white is in nits (auto: Windows' SDR content brightness); hdr peak sets the display's peak in nits (auto: what the monitor tells Windows). Needs the gpu renderer. Usage: hdr <auto|off>, hdr white <auto|80-500>, hdr peak <auto|200-10000>");
        commandDescriptions.put("custom", CustomGame.CONSOLE_HELP);
        commandDescriptions.put("split", "Split screen's choices, as on its Settings tab: how the window is shared,"
                + " the computer cars, where the players are heard, each player's controller and keys. Usage: split,"
                + " split view <auto|side|stacked>, split cars <0-5>, split sound <one|events|each>,"
                + " split pad <1|2> <auto|none|1-4>, split keys <1|2> <action> <key> [second key], split keys reset");
        commandDescriptions.put("camera", "The chase view as you like it, drawing only (the race keeps the game's own camera): camera fov <75-130> (% of the game's own), camera distance <50-200>, camera height <50-200>, camera smoothing <off|light|medium|heavy>, camera classic. Saved.");
        commandDescriptions.put("gamepad", "Game controllers (Xbox, PlayStation, Switch and others): RT or A accelerates, LT or X brakes, the left stick or d-pad steers, B is the handbrake, LB/RB look back, Y changes the view, Start pauses; in menus the stick moves and A selects. Hard hits shake the pad; while a pad was used last the screens name its buttons. The stick steers Classic (the whole lock past the dead zone), Linear or Progressive (by how far it is pushed). Usage: gamepad <on|off>, gamepad rumble <on|off>, gamepad steering <classic|linear|progressive>, gamepad deadzone <5-60>, gamepad sensitivity <50-200>");
        commandDescriptions.put("msaa", "Smooths the edges of the polygons in races drawn on the graphics card by taking 2, 4, 8 or 16 samples per pixel (multisampling, MSAA); off keeps the game's own hard edges. A card that cannot do as many does the most it can. Usage: msaa <off|2|4|8|16>");
        commandDescriptions.put("volume", "The 3D sound's volumes, in percent: master, engines, effects (crashes, skids, the wreck, the repair, the wind), music and interface (countdown, checkpoints, menus). Classic plays at its own levels. Usage: volume <bus> <0-100>");
        commandDescriptions.put("music", "In 3d sound the stage and menu music plays through libopenmpt; separation sets how far apart its left and right are, 0 (mono) to 200, 100 being an Amiga's hard left and right (default 70). Usage: music separation <0-200>");
        commandDescriptions.put("sound", "3d (the default) hears every car where it is, with smooth engines, HRTF on headphones, Doppler and distance; classic plays the game's own sound exactly as before; mono mixes the 3D sound to one channel, the same in both ears. Usage: sound <3d|classic>, sound mono <on|off>, sound <occlusion|paths|reverb> <on|off>, sound hdr <off|6|12|18|24>. occlusion muffles a car behind the track; paths brings it round a crest or the end of a wall; reverb lets half-pipes, walls and canyons ring on where you are, and throws each car's sound back from what stands around it as an echo. hdr: HDR audio, the everyday sounds that many dB below full scale so crashes and a wreck stand out. sound devices lists the output devices; sound speaker chooses where the game plays (default follows Windows); sound second chooses a second device for race events and clicks (off for none), by its number in the list or part of its name; sound second plays all|events.");
        commandDescriptions.put("mods", "Lists the mods in the mods folder in the order they apply; a mod is a folder that mirrors data (models, images and sounds for the .radq archives, stages and music as they are) and replaces the game's files of the same name. mods/load-order.txt sets the order (a later mod wins, -name turns one off). mods reload reads the folder again: models at the main menu, stages and music with the next race, images and sounds at the next start. Usage: mods, mods reload");
        commandDescriptions.put("ssaa", "Ultra quality for races drawn on the graphics card: draws the scene with 2, 4 or 8 times the pixels it is shown with (4x: twice the width and height, so 4K on a 1080p screen) and averages them down, which smooths every edge and outline and stops thin lines shimmering. Works with msaa. With dynres on, it gives way first when the card cannot keep up. Off by default. Usage: ssaa <off|2x|4x|8x>");
        commandDescriptions.put("dynres", "When the graphics card cannot draw a race at the window's full size in time for the next frame, draws it smaller (down to the given percent of the window, never below the game's own 1280x720) and scales it up smoothly; the HUD stays sharp. Steps down at once and back up slowly, so the picture does not pump. On by default, down to 50%. Usage: dynres <on|off|25-100>");
        commandDescriptions.put("renderer", "gpu puts frames on screen through the graphics card (Direct3D 11), which scales them for free; software draws them with Java2D. Usage: renderer <gpu|software>");
        commandDescriptions.put("keys", "Which keys do what. keys lists them; keys <action> <key> [second key] gives an action its keys (- for none), taking them from wherever they were; keys reset puts back the game's own. Actions: accelerate, brake, left, right, handbrake, look, lookother, view, pause, arrow, music, sounds. Keys: a letter or digit, or a name such as space, shift, ctrl, alt, up, num8. Escape, Enter, F3, F11, Page Up, Page Down and Tab stay the game's. Usage: keys [reset | <action> <key> [second key]]");
        commandDescriptions.put("vsync", "Whether frames wait for the display's refresh. auto (the default): with the match and vrr frame rates, which are paced to it; not with a cap or unlimited, where each frame goes out the moment it is ready, for the least lag, and the picture may tear. on always waits (no tearing, at most the display's rate); off never does. Only for the gpu renderer. Usage: vsync <auto|on|off>");
        commandDescriptions.put("overlay", "The performance overlay: frames a second, frame time and the graphics card's share of it, the 90% and 99% frame times, memory, video memory, the caches on disk and a frame time graph, in a corner of the picture. Settings, Advanced chooses the readouts; all turns every one on. F3 shows and hides it. Usage: overlay <on|all|off|topleft|topright|bottomleft|bottomright>");
        commandDescriptions.put("extras", "Lists the extras' switches (skidmarks, wing trail, damage and heat, helmet cam, rebuilt engine sound, powerups, suspension, exploding wrecks, tailwhip, weather, car personalities, PhysX debris, custom game, night: off, lights or night), or sets one, or sets them all to a preset (Classic: none; LIT: every look and sound extra; Everything: every extra; the weather keeps its choice); until 1.0 each is off by default. Usage: extras [<classic|lit|everything>] or extras [<switch> <on|off|value>]");
        commandDescriptions.put("effects", "Dust and flying debris move on every frame (smooth) or once a game tick, as the original drew them. Usage: effects smooth <on|off>");
        commandDescriptions.put("runahead", "Shows race frames one tick ahead with the keys held now, for 53 ms less input lag. Usage: runahead <on|off>");
        commandDescriptions.put("fps", "Sets the frame rate limit. auto matches the monitor; vrr, for G-Sync and FreeSync monitors, holds frames just under its refresh rate so they stay in the variable-refresh range; unlimited removes the cap. On battery frames are held to 60 a second unless fps battery says otherwise. Usage: fps <auto|vrr|unlimited|30-1000>, fps battery <off|30-1000>");
        commandDescriptions.put("clear", "Clears the console.");
        commandDescriptions.put("connect", "Connects to a test server. Usage: connect <ip:port>");
        commandDescriptions.put("help", "Displays help information. Usage: help <command>");
    }
}
