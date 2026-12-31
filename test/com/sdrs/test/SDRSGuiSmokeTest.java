package com.sdrs.test;

import com.sdrs.SDRSApplication;
import com.sdrs.alerts.OfflineSMSAlert;
import com.sdrs.enums.DisasterType;
import com.sdrs.model.DisasterZone;
import com.sdrs.ui.SDRSSwingApp;
import com.sdrs.ui.theme.ThemeManager;

import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPasswordField;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JToggleButton;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JToolTip;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.Graphics2D;
import java.awt.Component;
import java.awt.Container;
import java.awt.Window;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

 

 
public class SDRSGuiSmokeTest {
    private static String smokeIncidentId;
    private static String smokeIncidentName;
    private static final List<String> MODULES = List.of(
            "dashboard", "zones", "alerts", "verification", "reporters",
            "fleet", "dispatch", "missions", "mission_history",
            "hospitals", "shelters", "inventory",
            "sms", "audit", "settings"
    );

    public static void main(String[] args) throws Exception {
        Path outDir = args.length > 0 ? Path.of(args[0]) : Path.of("out", "screenshots");
        Files.createDirectories(outDir);
        Path dataDir = copySmokeData();
        Path reportsDir = Files.createTempDirectory("sdrs-gui-reports-");

        ThemeManager tm = ThemeManager.getInstance();

        final SDRSSwingApp[] appRef = new SDRSSwingApp[1];
        SwingUtilities.invokeAndWait(() -> {
            SDRSSwingApp.installTheme();
            tm.setMode(ThemeManager.ThemeMode.LIGHT);
            tm.toggleTheme();
            SDRSApplication backend = new SDRSApplication(dataDir, reportsDir);
            appRef[0] = new SDRSSwingApp(backend);
            appRef[0].show();
        });

        Thread.sleep(500);
        verifyDarkOnly(appRef[0]);
        verifyTooltipTheme(appRef[0]);
        verifyCitizenSmsOption(appRef[0]);
        verifyGroupedIncidentNotification(appRef[0]);
        verifyPasswordVisibilityToggle(appRef[0]);
        verifySearchFieldTheme(appRef[0].getMainFrame());
        verifySpinnerEditorTheme();
        captureFrame(appRef[0].getMainFrame(), outDir.resolve("sdrs_01_citizen_portal.png"));

        SwingUtilities.invokeAndWait(() -> appRef[0].showAdminViewForTest());
        Thread.sleep(450);
        SwingUtilities.invokeAndWait(() -> appRef[0].switchModule("shelters"));
        Thread.sleep(220);
        verifyShelterReleaseSelection(appRef[0].getMainFrame(), appRef[0]);

        for (String module : MODULES) {
            SwingUtilities.invokeAndWait(() -> appRef[0].switchModule(module));
            Thread.sleep(220);
            if ("dashboard".equals(module)) {
                captureFrame(appRef[0].getMainFrame(), outDir.resolve("sdrs_02_dashboard_dark.png"));
            } else if ("alerts".equals(module)) {
                verifyResourceControls(appRef[0].getMainFrame(), "verify-citizen-report");
            } else if ("verification".equals(module)) {
                verifyResourceControls(appRef[0].getMainFrame(), "verification-verify-citizen");
            } else if ("zones".equals(module)) {
                captureFrame(appRef[0].getMainFrame(), outDir.resolve("sdrs_03_zones.png"));
            } else if ("dispatch".equals(module)) {
                verifyDispatchZoneSearchSelection(appRef[0].getMainFrame());
                verifyManualDispatch(appRef[0]);
                captureFrame(appRef[0].getMainFrame(), outDir.resolve("sdrs_04_dispatch.png"));
            } else if ("fleet".equals(module)) {
                verifyResourceControls(appRef[0].getMainFrame(), "fleet-add-unit", "fleet-remove-unit");
                captureFrame(appRef[0].getMainFrame(), outDir.resolve("sdrs_05_fleet.png"));
            } else if ("mission_history".equals(module)) {
                verifyMissionHistory(appRef[0].getMainFrame());
            } else if ("audit".equals(module)) {
                verifyAuditReportTable(appRef[0].getMainFrame());
                captureFrame(appRef[0].getMainFrame(), outDir.resolve("sdrs_07_audit_report.png"));
            } else if ("hospitals".equals(module)) {
                verifyResourceControls(appRef[0].getMainFrame(), "hospital-add", "hospital-remove");
                verifyHorizontalScrollButtons(appRef[0].getMainFrame(), "hospital-allocation-table");
            } else if ("shelters".equals(module)) {
                verifyResourceControls(appRef[0].getMainFrame(), "shelter-add", "shelter-remove");
                verifyHorizontalScrollButtons(appRef[0].getMainFrame(), "shelter-capacity-table");
                verifyShelterSpinnerDialogTheme(appRef[0].getMainFrame());
            } else if ("inventory".equals(module)) {
                verifyResourceControls(appRef[0].getMainFrame(), "inventory-decrease-stock");
                verifyResourceControls(appRef[0].getMainFrame(), "inventory-set-limits");
                captureFrame(appRef[0].getMainFrame(), outDir.resolve("sdrs_08_inventory.png"));
            }
        }

        
        SwingUtilities.invokeAndWait(() -> {
            tm.setMode(ThemeManager.ThemeMode.DARK);
            appRef[0].switchModule("dashboard");
        });
        Thread.sleep(450);
        verifySearchFieldTheme(appRef[0].getMainFrame());
        verifySpinnerEditorTheme();
        captureFrame(appRef[0].getMainFrame(), outDir.resolve("sdrs_06_dashboard_dark.png"));

        for (String module : MODULES) {
            SwingUtilities.invokeAndWait(() -> appRef[0].switchModule(module));
            if ("shelters".equals(module)) {
                verifyShelterSpinnerDialogTheme(appRef[0].getMainFrame());
            }
        }

        SwingUtilities.invokeAndWait(() -> {
            appRef[0].getMainFrame().dispose();
        });
        deleteTempDirectory(dataDir);
        deleteTempDirectory(reportsDir);
        System.out.println("GUI_SMOKE_PASS modules=" + MODULES.size() + " screenshots=" + outDir.toAbsolutePath());
        System.exit(0);
    }

    private static void verifyPasswordVisibilityToggle(SDRSSwingApp app) throws Exception {
        AtomicReference<String> result = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            JFrame frame = app.getMainFrame();
            JButton loginNavigation = findComponent(frame, "admin-login-navigation", JButton.class);
            if (loginNavigation == null) {
                result.set("admin login navigation is missing");
                return;
            }
            loginNavigation.doClick();
            JPasswordField password = findComponent(frame, "admin-password-field", JPasswordField.class);
            JToggleButton toggle = findComponent(frame, "admin-password-toggle", JToggleButton.class);
            if (password == null || toggle == null) {
                result.set("password visibility control is missing");
                return;
            }
            char maskedEcho = password.getEchoChar();
            toggle.doClick();
            if (password.getEchoChar() != (char) 0) {
                result.set("password did not become visible");
                return;
            }
            toggle.doClick();
            if (password.getEchoChar() != maskedEcho) {
                result.set("password did not return to masked mode");
                return;
            }
            JButton back = findComponent(frame, "admin-back-citizen", JButton.class);
            if (back == null) {
                result.set("back to citizen portal control is missing");
                return;
            }
            back.doClick();
        });
        if (result.get() != null) throw new AssertionError(result.get());
    }

    private static void verifyTooltipTheme(SDRSSwingApp app) throws Exception {
        AtomicReference<String> result = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            ThemeManager tm = ThemeManager.getInstance();
            JToolTip tooltip = new JToolTip();
            tooltip.updateUI();
            if (!tm.surface().equals(tooltip.getBackground())
                    || !tm.text().equals(tooltip.getForeground())) {
                result.set("table tooltip colors are not readable in the dark theme: background="
                        + tooltip.getBackground() + ", foreground=" + tooltip.getForeground()
                        + ", expected=" + tm.surface() + "/" + tm.text());
            }
        });
        if (result.get() != null) throw new AssertionError(result.get());
    }

    private static void verifyCitizenSmsOption(SDRSSwingApp app) throws Exception {
        AtomicReference<String> result = new AtomicReference<>();
        String reportId = UUID.randomUUID().toString();
        String location = "GUI Smoke Incident " + reportId;
        String details = "Offline report from GUI smoke test " + reportId;
        String phone = "03" + String.format("%09d", System.currentTimeMillis() % 1_000_000_000L);
        SwingUtilities.invokeAndWait(() -> {
            JFrame frame = app.getMainFrame();
            JButton smsButton = findComponent(frame, "citizen-offline-sms-submit", JButton.class);
            if (smsButton == null || !"Submit as Offline SMS".equals(smsButton.getText())) {
                result.set("public portal is missing its offline SMS report option");
                return;
            }
            findComponent(frame, "citizen-location-field", JTextField.class).setText(location);
            findComponent(frame, "citizen-disaster-type", JComboBox.class).setSelectedItem(DisasterType.FLOOD);
            findComponent(frame, "citizen-trapped-count", JSpinner.class).setValue(2);
            findComponent(frame, "citizen-injured-count", JSpinner.class).setValue(1);
            findComponent(frame, "citizen-critical-count", JSpinner.class).setValue(1);
            findComponent(frame, "citizen-phone-field", JTextField.class).setText(phone);
            findComponent(frame, "citizen-description-field", JTextArea.class)
                    .setText(details);
            smsButton.doClick();
        });
        if (result.get() == null) {
            long deadline = System.currentTimeMillis() + 10000;
            while (System.currentTimeMillis() < deadline) {
                Thread.sleep(100);
                SwingUtilities.invokeAndWait(() -> {
                    JTextArea feedback = findComponent(app.getMainFrame(), "citizen-report-feedback", JTextArea.class);
                    if (feedback != null && feedback.getText().startsWith("Offline SMS queued.")) {
                        result.set("DONE");
                    } else if (feedback != null && feedback.getText().startsWith("Report not submitted:")) {
                        result.set(feedback.getText());
                    }
                });
                if (result.get() != null) break;
            }
        }
        if (result.get() == null) result.set("offline SMS submission did not finish");
        if ("DONE".equals(result.get())) {
            OfflineSMSAlert alert = app.getApp().getSmsBuffer().getPendingPackets().stream()
                    .filter(packet -> packet.getDetails().equals(details))
                    .findFirst().orElse(null);
            boolean incidentSaved = app.getApp().getZones().stream()
                    .anyMatch(zone -> zone.getZoneName().equals(location)
                            && zone.getTrappedCount() == 2 && zone.getInjuredCount() == 1
                            && zone.getCriticalInjuryCount() == 1);
            if (alert == null || !incidentSaved) {
                result.set("offline SMS submission did not persist its alert and incident data");
            } else {
                DisasterZone incident = app.getApp().getZones().stream()
                        .filter(zone -> zone.getZoneName().equals(location))
                        .findFirst().orElseThrow();
                smokeIncidentId = incident.getZoneId();
                smokeIncidentName = incident.getZoneName();
            }
        }
        if ("DONE".equals(result.get())) result.set(null);
        if (result.get() != null) throw new AssertionError(result.get());
    }

    private static void verifyGroupedIncidentNotification(SDRSSwingApp app) throws Exception {
        String location = "Grouped GUI Incident " + UUID.randomUUID();
        submitOfflineSms(app, location, "First report for the same area",
                "030" + String.format("%08d", System.currentTimeMillis() % 100_000_000L), 2, 1);
        waitForPendingReportCount(app, location, 1);
        submitOfflineSms(app, location, "Second report for the same area",
                "031" + String.format("%08d", (System.currentTimeMillis() + 1) % 100_000_000L), 3, 1);
        waitForPendingReportCount(app, location, 2);

        String zoneId = app.getApp().getZones().stream()
                .filter(zone -> zone.getZoneName().equals(location))
                .map(DisasterZone::getZoneId)
                .findFirst().orElseThrow();
        Field field = SDRSSwingApp.class.getDeclaredField("pendingDispatchNotifications");
        field.setAccessible(true);
        Map<?, ?> pending = (Map<?, ?>) field.get(app);
        if (pending.size() != 2 || !pending.containsKey(zoneId)) {
            throw new AssertionError("same-area reports did not remain in one pending notification");
        }
    }

    private static void submitOfflineSms(SDRSSwingApp app, String location, String details,
                                         String phone, int trapped, int injured) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JFrame frame = app.getMainFrame();
            JButton smsButton = findComponent(frame, "citizen-offline-sms-submit", JButton.class);
            findComponent(frame, "citizen-location-field", JTextField.class).setText(location);
            findComponent(frame, "citizen-disaster-type", JComboBox.class).setSelectedItem(DisasterType.FLOOD);
            findComponent(frame, "citizen-trapped-count", JSpinner.class).setValue(trapped);
            findComponent(frame, "citizen-injured-count", JSpinner.class).setValue(injured);
            findComponent(frame, "citizen-critical-count", JSpinner.class).setValue(0);
            findComponent(frame, "citizen-phone-field", JTextField.class).setText(phone);
            findComponent(frame, "citizen-description-field", JTextArea.class).setText(details);
            smsButton.doClick();
        });
    }

    private static void waitForPendingReportCount(SDRSSwingApp app, String location,
                                                  int expectedCount) throws Exception {
        long deadline = System.currentTimeMillis() + 10000;
        while (System.currentTimeMillis() < deadline) {
            if (getPendingReportCount(app, location) == expectedCount) return;
            Thread.sleep(100);
        }
        throw new AssertionError("same-area report count did not reach " + expectedCount);
    }

    private static int getPendingReportCount(SDRSSwingApp app, String location) throws Exception {
        String zoneId = app.getApp().getZones().stream()
                .filter(zone -> zone.getZoneName().equals(location))
                .map(DisasterZone::getZoneId)
                .findFirst().orElse(null);
        if (zoneId == null) return 0;
        Field field = SDRSSwingApp.class.getDeclaredField("pendingDispatchNotifications");
        field.setAccessible(true);
        Map<?, ?> pending = (Map<?, ?>) field.get(app);
        Object notification = pending.get(zoneId);
        if (notification == null) return 0;
        Method reportCount = notification.getClass().getDeclaredMethod("reportCount");
        reportCount.setAccessible(true);
        return (Integer) reportCount.invoke(notification);
    }

    private static void verifySearchFieldTheme(JFrame frame) throws Exception {
        AtomicReference<String> result = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            JTextField search = findComponent(frame, "global-search-field", JTextField.class);
            if (search == null || !Color.WHITE.equals(search.getSelectedTextColor())
                    || !ThemeManager.getInstance().secondary().equals(search.getSelectionColor())
                    || !ThemeManager.getInstance().text().equals(search.getForeground())) {
                result.set("global search text selection does not retain theme contrast");
            }
        });
        if (result.get() != null) throw new AssertionError(result.get());
    }

    private static void verifyDarkOnly(SDRSSwingApp app) {
        ThemeManager tm = ThemeManager.getInstance();
        if (!tm.isDark() || tm.getMode() != ThemeManager.ThemeMode.DARK) {
            throw new AssertionError("SDRS did not enforce the dark-only theme");
        }
        JTextField location = findComponent(app.getMainFrame(), "citizen-location-field", JTextField.class);
        if (location == null || !location.isOpaque() || !tm.surface().equals(location.getBackground())
                || !(location.getUI() instanceof javax.swing.plaf.basic.BasicTextFieldUI)) {
            throw new AssertionError("Citizen text fields do not retain dark styling when focused");
        }
    }

    private static void verifySpinnerEditorTheme() throws Exception {
        AtomicReference<String> result = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            ThemeManager tm = ThemeManager.getInstance();
            JSpinner spinner = new JSpinner();
            tm.styleInput(spinner);
            JSpinner.DefaultEditor editor = (JSpinner.DefaultEditor) spinner.getEditor();
            JTextField field = editor.getTextField();
            if (!field.isOpaque() || !tm.surface().equals(field.getBackground())
                    || !tm.text().equals(field.getForeground())
                    || !(field.getUI() instanceof javax.swing.plaf.basic.BasicFormattedTextFieldUI)
                    || !tm.surface().equals(javax.swing.UIManager.getColor("FormattedTextField.background"))
                    || !tm.text().equals(javax.swing.UIManager.getColor("FormattedTextField.foreground"))) {
                result.set("spinner editor colors do not match the current theme");
            }
        });
        if (result.get() != null) throw new AssertionError(result.get());
    }

    private static void verifyShelterSpinnerDialogTheme(JFrame frame) throws Exception {
        AtomicReference<String> result = new AtomicReference<>();
        Timer inspectAndClose = new Timer(200, event -> {
            JDialog dialog = Arrays.stream(Window.getWindows())
                    .filter(window -> window instanceof JDialog && window.isShowing())
                    .map(window -> (JDialog) window)
                    .filter(window -> "Release Shelter Capacity".equals(window.getTitle()))
                    .findFirst().orElse(null);
            if (dialog == null) return;
            JSpinner spinner = findComponent(dialog, null, JSpinner.class);
            if (spinner == null) {
                result.set("shelter release dialog is missing its quantity spinner");
            } else {
                ThemeManager tm = ThemeManager.getInstance();
                JSpinner.DefaultEditor editor = (JSpinner.DefaultEditor) spinner.getEditor();
                JTextField field = editor.getTextField();
                if (!field.isOpaque() || !tm.surface().equals(field.getBackground())
                        || !tm.text().equals(field.getForeground())) {
                    result.set("shelter dialog quantity field has incorrect theme contrast");
                } else {
                    result.set("DONE");
                }
            }
            dialog.dispose();
            ((Timer) event.getSource()).stop();
        });
        inspectAndClose.setRepeats(true);
        SwingUtilities.invokeAndWait(() -> {
            JButton release = findComponent(frame, "shelter-release-capacity", JButton.class);
            if (release == null) {
                result.set("shelter release control is missing");
                return;
            }
            inspectAndClose.start();
            release.doClick();
        });
        inspectAndClose.stop();
        if (result.get() == null) result.set("shelter release dialog did not open");
        if (!"DONE".equals(result.get())) throw new AssertionError(result.get());
    }

    private static void verifyShelterReleaseSelection(JFrame frame, SDRSSwingApp app) throws Exception {
        List<com.sdrs.model.ReliefShelter> shelters = app.getApp().getShelters();
        if (shelters.size() < 2 || shelters.get(1).getOccupiedCapacity() < 1) return;
        int firstOccupied = shelters.get(0).getOccupiedCapacity();
        int targetOccupied = shelters.get(1).getOccupiedCapacity();
        AtomicReference<String> result = new AtomicReference<>();
        Timer submitRelease = new Timer(200, event -> {
            JDialog dialog = Arrays.stream(Window.getWindows())
                    .filter(window -> window instanceof JDialog && window.isShowing())
                    .map(window -> (JDialog) window)
                    .filter(window -> "Release Shelter Capacity".equals(window.getTitle()))
                    .findFirst().orElse(null);
            if (dialog == null) return;
            JComboBox<?> shelterBox = findComponent(dialog, null, JComboBox.class);
            JSpinner count = findComponent(dialog, null, JSpinner.class);
            JButton confirm = dialog.getRootPane().getDefaultButton();
            if (shelterBox == null || count == null || confirm == null) {
                result.set("release dialog is missing a shelter, count, or confirmation control");
            } else {
                shelterBox.setSelectedIndex(1);
                count.setValue(10);
                confirm.doClick();
                result.set("DONE");
            }
            if (dialog.isShowing()) dialog.dispose();
            ((Timer) event.getSource()).stop();
        });
        submitRelease.setRepeats(true);
        SwingUtilities.invokeAndWait(() -> {
            JButton release = findComponent(frame, "shelter-release-capacity", JButton.class);
            if (release == null) {
                result.set("shelter release control is missing");
                return;
            }
            submitRelease.start();
            release.doClick();
        });
        long deadline = System.currentTimeMillis() + 50000;
        while (result.get() == null && System.currentTimeMillis() < deadline) Thread.sleep(50);
        submitRelease.stop();
        if (!"DONE".equals(result.get())) {
            throw new AssertionError(result.get() == null ? "shelter release dialog did not open" : result.get());
        }
        if (shelters.get(0).getOccupiedCapacity() != firstOccupied
                || shelters.get(1).getOccupiedCapacity() != targetOccupied - 10) {
            throw new AssertionError("shelter capacity release changed the wrong shelter or did not persist");
        }
    }

    private static void verifyResourceControls(JFrame frame, String... names) throws Exception {
        AtomicReference<String> result = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            for (String name : names) {
                if (findComponent(frame, name, JButton.class) == null) {
                    result.set("resource management control is missing: " + name);
                    return;
                }
            }
        });
        if (result.get() != null) throw new AssertionError(result.get());
    }

    private static void verifyHorizontalScrollButtons(JFrame frame, String tableName) throws Exception {
        AtomicReference<String> result = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            frame.validate();
            JTable table = findComponent(frame, tableName, JTable.class);
            JScrollPane scroll = table == null ? null
                    : (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, table);
            if (scroll == null) {
                result.set("table scroll pane is missing: " + tableName);
                return;
            }
            JScrollBar bar = scroll.getHorizontalScrollBar();
            if (!bar.isVisible() || bar.getMaximum() <= bar.getVisibleAmount()) {
                result.set("table does not expose a working horizontal scrollbar: " + tableName);
                return;
            }
            bar.setValue(0);
            Component increase = Arrays.stream(bar.getComponents())
                    .filter(component -> component instanceof JButton && component.getX() >= bar.getWidth() / 2)
                    .findFirst().orElse(null);
            if (!(increase instanceof JButton button)) {
                result.set("horizontal scrollbar arrow buttons are missing: " + tableName);
                return;
            }
            long now = System.currentTimeMillis();
            button.dispatchEvent(new MouseEvent(button, MouseEvent.MOUSE_PRESSED, now,
                    InputEvent.BUTTON1_DOWN_MASK, button.getWidth() / 2, button.getHeight() / 2, 1, false,
                    MouseEvent.BUTTON1));
            button.dispatchEvent(new MouseEvent(button, MouseEvent.MOUSE_RELEASED, now + 20,
                    0, button.getWidth() / 2, button.getHeight() / 2, 1, false, MouseEvent.BUTTON1));
            if (bar.getValue() <= 0) {
                result.set("horizontal scrollbar arrow did not advance: " + tableName);
            }
        });
        if (result.get() != null) throw new AssertionError(result.get());
    }

    private static void captureFrame(JFrame frame, Path target) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            frame.validate();
            frame.repaint();
            BufferedImage img = new BufferedImage(frame.getWidth(), frame.getHeight(), BufferedImage.TYPE_INT_ARGB);
            Graphics2D g2 = img.createGraphics();
            frame.paint(g2);
            g2.dispose();
            try {
                ImageIO.write(img, "png", target.toFile());
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
    }

    private static void verifyDispatchZoneSearchSelection(JFrame frame) throws Exception {
        AtomicReference<String> result = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            JButton chooser = findComponent(frame, "dispatch-zone-select", JButton.class);
            if (chooser == null) {
                result.set("dispatch incident selector not found");
                return;
            }
            Timer selectFirstSearchResult = new Timer(250, event -> {
                JDialog dialog = Arrays.stream(Window.getWindows())
                        .filter(window -> window instanceof JDialog && window.isShowing())
                        .map(window -> (JDialog) window)
                        .filter(window -> "Search and Select Incident".equals(window.getTitle()))
                        .findFirst().orElse(null);
                if (dialog == null) {
                    result.set("search dialog did not open");
                    ((Timer) event.getSource()).stop();
                    return;
                }
                JTextField search = findComponent(dialog, "dispatch-zone-search-field", JTextField.class);
                JTable zones = findComponent(dialog, "dispatch-zone-results-table", JTable.class);
                JButton select = findComponent(dialog, "dispatch-zone-confirm-selection", JButton.class);
                if (search == null || zones == null || select == null || zones.getRowCount() == 0) {
                    result.set("search dialog is missing its input, results, or selectable incidents");
                    dialog.dispose();
                    ((Timer) event.getSource()).stop();
                    return;
                }
                search.setText(smokeIncidentId);
                if (zones.getRowCount() != 1
                        || !smokeIncidentId.equals(String.valueOf(zones.getValueAt(0, 0)))) {
                    result.set("incident search did not filter to the selected zone");
                    dialog.dispose();
                    ((Timer) event.getSource()).stop();
                    return;
                }
                zones.setRowSelectionInterval(0, 0);
                select.doClick();
                ((Timer) event.getSource()).stop();
            });
            selectFirstSearchResult.setRepeats(false);
            selectFirstSearchResult.start();
            chooser.doClick();

            JLabel selection = findComponent(frame, "dispatch-selected-zone-name", JLabel.class);
            if (result.get() == null && (selection == null || selection.getText().isBlank()
                    || "No incident selected".equals(selection.getText()))) {
                result.set("selected incident was not shown in the dispatch console");
            }
        });
        if (result.get() != null) {
            throw new AssertionError("Dispatch searchable selection failed: " + result.get());
        }
    }

    private static void verifyManualDispatch(SDRSSwingApp app) throws Exception {
        DisasterZone zone = app.getApp().getZones().stream()
                .filter(candidate -> candidate.getZoneId().equals(smokeIncidentId))
                .findFirst().orElseThrow(() -> new AssertionError("reported incident is missing"));
        List<com.sdrs.fleet.RescueUnit> eligible =
                app.getApp().getDispatchCenter().findEligibleUnitsForRescue(zone);
        if (eligible.isEmpty()) throw new AssertionError("no compatible rescue unit is available for smoke incident");
        com.sdrs.fleet.RescueUnit selectedUnit = eligible.get(0);
        AtomicReference<String> result = new AtomicReference<>();
        Timer closeDispatchDialog = new Timer(150, event -> {
            JDialog dialog = Arrays.stream(Window.getWindows())
                    .filter(window -> window instanceof JDialog && window.isShowing())
                    .map(window -> (JDialog) window)
                    .filter(window -> window.getTitle().contains("Dispatch"))
                    .findFirst().orElse(null);
            if (dialog != null) {
                String title = dialog.getTitle();
                dialog.dispose();
                result.set("Dispatch Confirmation".equals(title) ? "DONE" : "ERROR: " + title);
                ((Timer) event.getSource()).stop();
            }
        });
        closeDispatchDialog.start();
        SwingUtilities.invokeAndWait(() -> {
            JComboBox<?> units = findComponent(app.getMainFrame(), "dispatch-unit-selection", JComboBox.class);
            JButton dispatch = findComponent(app.getMainFrame(), "dispatch-selected-unit", JButton.class);
            if (units == null || dispatch == null) {
                result.set("manual dispatch controls are missing");
                closeDispatchDialog.stop();
                return;
            }
            int unitIndex = app.getApp().getFleet().indexOf(selectedUnit);
            if (unitIndex < 0) {
                result.set("compatible rescue unit is missing from dispatch selection");
                closeDispatchDialog.stop();
                return;
            }
            units.setSelectedIndex(unitIndex);
            dispatch.doClick();
        });
        long deadline = System.currentTimeMillis() + 150000;
        while (result.get() == null && System.currentTimeMillis() < deadline) Thread.sleep(100);
        closeDispatchDialog.stop();
        if (!"DONE".equals(result.get())) {
            throw new AssertionError(result.get() == null ? "manual dispatch did not finish" : result.get());
        }
        boolean missionCreated = app.getApp().getDispatchCenter().getMissionHistory().stream()
                .anyMatch(mission -> mission.getDisasterZone() != null
                        && smokeIncidentId.equals(mission.getDisasterZone().getZoneId()));
        AtomicReference<Boolean> logUpdated = new AtomicReference<>(false);
        SwingUtilities.invokeAndWait(() -> {
            JTable log = findComponent(app.getMainFrame(), "dispatch-execution-log", JTable.class);
            if (log != null) {
                for (int row = 0; row < log.getRowCount(); row++) {
                    String incident = String.valueOf(log.getValueAt(row, 2));
                    if (incident.contains(smokeIncidentId) && incident.contains(smokeIncidentName)) {
                        logUpdated.set(true);
                        break;
                    }
                }
            }
        });
        if (!missionCreated || !logUpdated.get()) {
            throw new AssertionError("manual dispatch did not update mission history and execution log");
        }
    }

    private static void verifyMissionHistory(JFrame frame) throws Exception {
        AtomicReference<String> result = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            JTable history = findComponent(frame, "mission-history-table", JTable.class);
            if (history == null || history.getRowCount() == 0) {
                result.set("mission history did not display existing mission records");
                return;
            }
            String zoneLabel = String.valueOf(history.getValueAt(0, 1));
            if (!"N/A".equals(zoneLabel) && (!zoneLabel.contains("(") || !zoneLabel.contains(")"))) {
                result.set("mission history zone column is missing a readable zone name and ID");
                return;
            }
            boolean citizenMissionVisible = false;
            for (int row = 0; row < history.getRowCount(); row++) {
                if (String.valueOf(history.getValueAt(row, 1)).contains(smokeIncidentId)
                        && String.valueOf(history.getValueAt(row, 1)).contains(smokeIncidentName)) {
                    citizenMissionVisible = true;
                    break;
                }
            }
            if (!citizenMissionVisible) {
                result.set("manually dispatched citizen incident is missing from mission history");
            }
        });
        if (result.get() != null) {
            throw new AssertionError("Mission history UI check failed: " + result.get());
        }
    }

    private static void verifyAuditReportTable(JFrame frame) throws Exception {
        AtomicReference<String> result = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            JTable report = findComponent(frame, "audit-report-table", JTable.class);
            if (report == null || report.getRowCount() == 0) {
                result.set("audit report table is missing or empty");
                return;
            }
            if (!ThemeManager.getInstance().primary().equals(report.getTableHeader().getBackground())) {
                result.set("table header does not use the shared theme heading color");
                return;
            }
            Component heading = report.getTableHeader().getDefaultRenderer()
                    .getTableCellRendererComponent(report, "Section", false, false, 0, 0);
            if (!ThemeManager.getInstance().primary().equals(heading.getBackground())
                    || !Color.WHITE.equals(heading.getForeground())) {
                result.set("table headings are not visibly rendered with the shared theme colors");
                return;
            }
            List<String> sections = new java.util.ArrayList<>();
            for (int row = 0; row < report.getRowCount(); row++) {
                sections.add(String.valueOf(report.getValueAt(row, 0)));
            }
            for (String required : List.of("Alert Summary", "Mission Summary", "Inventory",
                    "Facilities Used", "Blacklisted Reporters", "Mission Details")) {
                if (!sections.contains(required)) {
                    result.set("audit report table is missing the " + required + " section");
                    return;
                }
            }
        });
        if (result.get() != null) {
            throw new AssertionError("Audit report UI check failed: " + result.get());
        }
    }

    private static <T extends Component> T findComponent(Container root, String name, Class<T> type) {
        if (type.isInstance(root) && (name == null || name.equals(root.getName()))) {
            return type.cast(root);
        }
        for (Component child : root.getComponents()) {
            if (type.isInstance(child) && (name == null || name.equals(child.getName()))) {
                return type.cast(child);
            }
            if (child instanceof Container container) {
                T found = findComponent(container, name, type);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static Path copySmokeData() throws Exception {
        Path source = Path.of("data");
        Path destination = Files.createTempDirectory("sdrs-gui-data-");
        if (Files.isDirectory(source)) {
            try (var files = Files.list(source)) {
                for (Path file : files.filter(Files::isRegularFile).toList()) {
                    if (file.getFileName().toString().equals("mission_history.txt")) {
                        List<String> lines = Files.readAllLines(file).stream()
                                .filter(line -> !line.contains("|ON_HOLD|"))
                                .toList();
                        Files.write(destination.resolve(file.getFileName()), lines);
                    } else {
                        Files.copy(file, destination.resolve(file.getFileName()), StandardCopyOption.REPLACE_EXISTING);
                    }
                }
            }
        }
        return destination;
    }

    private static void deleteTempDirectory(Path directory) throws Exception {
        try (var paths = Files.walk(directory)) {
            for (Path path : paths.sorted(java.util.Comparator.reverseOrder()).toList()) {
                Files.delete(path);
            }
        }
    }
}
