package tracker;

import javax.swing.*;
import java.nio.file.Path;

public class Main {
    public static void main(String[] args) {
        // Data lives in  <home>/AchievementTracker  unless a folder is passed as the first argument.
        Path dataDir = args.length > 0 ? Path.of(args[0])
                : Path.of(System.getProperty("user.home"), "AchievementTracker");

        SwingUtilities.invokeLater(() -> {
            System.setProperty("flatlaf.menuBarEmbedded", "true");
            Theme.apply(Theme.savedDark());
            try {
                new MainWindow(new AchievementStore(dataDir)).setVisible(true);
            } catch (Exception e) {
                JOptionPane.showMessageDialog(null, "Could not open data folder " + dataDir + ":\n" + e,
                        "Achievement Tracker", JOptionPane.ERROR_MESSAGE);
                System.exit(1);
            }
        });
    }
}
