package com.sdrs;

import com.sdrs.ui.SDRSSwingApp;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import java.nio.file.Path;

public class Main {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                SDRSSwingApp.installTheme();
                SDRSApplication app = new SDRSApplication(Path.of("data"), Path.of("reports"));
                new SDRSSwingApp(app).show();
            } catch (RuntimeException e) {
                String message = e.getMessage() == null ? e.toString() : e.getMessage();
                JOptionPane.showMessageDialog(null, message, "SDRS startup failed", JOptionPane.ERROR_MESSAGE);
            }
        });
    }
}
