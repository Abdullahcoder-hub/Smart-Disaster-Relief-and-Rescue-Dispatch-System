package com.sdrs.ui;

import com.sdrs.SDRSApplication;
import com.sdrs.alerts.AlertSource;
import com.sdrs.alerts.CitizenSOSAlert;
import com.sdrs.alerts.OfficerAlert;
import com.sdrs.enums.AlertStatus;
import com.sdrs.enums.DisasterType;
import com.sdrs.enums.MissionStatus;
import com.sdrs.enums.TerrainType;
import com.sdrs.enums.WeatherType;
import com.sdrs.enums.ZoneStatus;
import com.sdrs.exceptions.HospitalCapacityExceededException;
import com.sdrs.exceptions.InsufficientFuelException;
import com.sdrs.exceptions.NoUnitAvailableException;
import com.sdrs.exceptions.ShelterCapacityExceededException;
import com.sdrs.model.DisasterZone;
import com.sdrs.model.Mission;
import com.sdrs.model.ReporterProfile;
import com.sdrs.service.AdminAuthService;
import com.sdrs.ui.components.HeaderPanel;
import com.sdrs.ui.components.ModernButton;
import com.sdrs.ui.components.RoundedPanel;
import com.sdrs.ui.components.Sidebar;
import com.sdrs.ui.components.VectorIcons;
import com.sdrs.ui.panels.AlertsPanel;
import com.sdrs.ui.panels.AuditPanel;
import com.sdrs.ui.panels.DashboardPanel;
import com.sdrs.ui.panels.DispatchPanel;
import com.sdrs.ui.panels.FleetPanel;
import com.sdrs.ui.panels.HospitalsPanel;
import com.sdrs.ui.panels.InventoryPanel;
import com.sdrs.ui.panels.MissionsPanel;
import com.sdrs.ui.panels.OfflineSMSPanel;
import com.sdrs.ui.panels.PanelSupport;
import com.sdrs.ui.panels.RefreshablePanel;
import com.sdrs.ui.panels.ReportersPanel;
import com.sdrs.ui.panels.SettingsPanel;
import com.sdrs.ui.panels.SheltersPanel;
import com.sdrs.ui.panels.UIContext;
import com.sdrs.ui.panels.VerificationPanel;
import com.sdrs.ui.panels.ZonesPanel;
import com.sdrs.ui.theme.FontManager;
import com.sdrs.ui.theme.ThemeManager;
import com.sdrs.util.IdGenerator;
import com.sdrs.util.TimeUtils;
import com.sdrs.util.ValidationUtils;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Cursor;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

 



 
public final class SDRSSwingApp implements UIContext, ThemeManager.ThemeListener {
    private final SDRSApplication app;
    private final AdminAuthService authService = new AdminAuthService();
    private final JFrame frame = new JFrame("Smart Disaster Response System (SDRS)");
    private final CardLayout rootLayout = new CardLayout();
    private final JPanel rootScreens = new JPanel(rootLayout);

    private final CardLayout moduleLayout = new CardLayout();
    private final JPanel moduleCards = new JPanel(moduleLayout);
    private final Map<String, RefreshablePanel> panels = new LinkedHashMap<>();
    private final Map<String, String> viewTitles = new LinkedHashMap<>();
    private final List<ActivityEntry> activityEntries = new ArrayList<>();
    private final Map<String, PendingIncidentNotification> pendingDispatchNotifications = new LinkedHashMap<>();
    private final Set<String> dispatchingZoneIds = new HashSet<>();

    private Sidebar sidebar;
    private HeaderPanel headerPanel;
    private JPanel adminShell;
    private JLabel footerStatusLabel;
    private String activeViewId = "dashboard";
    private boolean adminSignedIn = false;

    private record IncidentReportReceipt(AlertSource alert, boolean offlineSms) {}
    private record PendingIncidentNotification(AlertSource alert, int reportCount) {}

    
    private JPanel citizenPage;
    private RoundedPanel citizenCard;
    private JPanel citizenHeaderBar;
    private JPanel loginPage;
    private RoundedPanel loginCard;
    private JPanel loginHeaderBar;
    private final List<JComponent> themedInputs = new ArrayList<>();
    private final List<JLabel> primaryTextLabels = new ArrayList<>();
    private final List<JLabel> mutedTextLabels = new ArrayList<>();
    private JScrollPane citizenScroll;
    private JScrollPane citizenDescScroll;

    public SDRSSwingApp(SDRSApplication app) {
        this.app = app;
        ThemeManager.getInstance().addListener(this);
        logActivity("SDRS desktop application initialized", "System", "OK");
        buildWindow();
        refreshAll();
    }

    public static void installTheme() {
        try {
            UIManager.setLookAndFeel("javax.swing.plaf.nimbus.NimbusLookAndFeel");
        } catch (Exception e) {
            throw new IllegalStateException("Could not initialize the SDRS visual theme.", e);
        }
        ThemeManager.getInstance().installDefaults();
    }

    public void show() {
        frame.setVisible(true);
    }

     

 
    public void switchModule(String viewId) {
        if (!panels.containsKey(viewId)) return;
        this.activeViewId = viewId;
        moduleLayout.show(moduleCards, viewId);
        if (sidebar != null) sidebar.setActive(viewId);
        if (headerPanel != null) headerPanel.setPageTitle(viewTitles.getOrDefault(viewId, "SDRS Command Center"));
        RefreshablePanel target = panels.get(viewId);
        if (target != null) {
            target.refreshData();
        }
    }

    public JFrame getMainFrame() {
        return frame;
    }

    public void showAdminViewForTest() {
        adminSignedIn = true;
        refreshAll();
        rootLayout.show(rootScreens, "admin");
    }

    private void buildWindow() {
        frame.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        frame.setMinimumSize(new Dimension(1024, 680));
        frame.setSize(1360, 840);
        frame.setLocationRelativeTo(null);

        citizenPage = createCitizenPage();
        loginPage = createAdminLoginPage();
        adminShell = createAdminShell();

        rootScreens.add(citizenPage, "citizen");
        rootScreens.add(loginPage, "login");
        rootScreens.add(adminShell, "admin");
        rootLayout.show(rootScreens, "citizen");

        frame.setLayout(new BorderLayout());
        frame.add(rootScreens, BorderLayout.CENTER);
        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent event) {
                if (!adminSignedIn) {
                    disposeAndExit();
                    return;
                }
                int choice = JOptionPane.showConfirmDialog(frame,
                        "Save system data and exit SDRS?", "Exit SDRS", JOptionPane.YES_NO_CANCEL_OPTION);
                if (choice == JOptionPane.CANCEL_OPTION || choice == JOptionPane.CLOSED_OPTION) {
                    return;
                }
                if (choice == JOptionPane.YES_OPTION) {
                    try {
                        app.saveData();
                    } catch (Exception e) {
                        showError("Could not save SDRS data", e);
                        return;
                    }
                }
                disposeAndExit();
            }
        });
        applyThemeToAll();
    }

    private void disposeAndExit() {
        if (headerPanel != null) headerPanel.dispose();
        ThemeManager.getInstance().removeListener(this);
        frame.dispose();
    }

    private JPanel createAdminShell() {
        JPanel shell = new JPanel(new BorderLayout());
        sidebar = new Sidebar(this::switchModule);
        headerPanel = new HeaderPanel(
                q -> refreshActivePanel(),
                this::showNotificationsDialog,
                () -> switchModule("settings"),
                () -> runAsync("Save All Data", "System", app::saveData,
                        () -> showMessage("Saved", "All SDRS data files and audit report saved.")),
                this::logoutAdmin
        );

        registerModules();

        footerStatusLabel = new JLabel();
        footerStatusLabel.setFont(FontManager.caption());
        footerStatusLabel.setBorder(new EmptyBorder(6, 18, 6, 18));

        JPanel mainArea = new JPanel(new BorderLayout());
        mainArea.setOpaque(false);
        mainArea.add(headerPanel, BorderLayout.NORTH);
        mainArea.add(moduleCards, BorderLayout.CENTER);
        mainArea.add(footerStatusLabel, BorderLayout.SOUTH);

        shell.add(sidebar, BorderLayout.WEST);
        shell.add(mainArea, BorderLayout.CENTER);
        return shell;
    }

    private void registerModules() {
        register("dashboard", "Emergency Operations Dashboard", new DashboardPanel(this));
        register("zones", "Disaster Zones", new ZonesPanel(this));
        register("alerts", "Alert Management", new AlertsPanel(this));
        register("verification", "Verification Engine", new VerificationPanel(this));
        register("reporters", "Reporter Management", new ReportersPanel(this));
        register("fleet", "Rescue Fleet", new FleetPanel(this));
        register("dispatch", "Dispatch Center", new DispatchPanel(this));
        register("missions", "Active Missions", new MissionsPanel(this, false));
        register("mission_history", "Mission History", new MissionsPanel(this, true));
        register("hospitals", "Hospitals & Critical Care", new HospitalsPanel(this));
        register("shelters", "Relief Shelters", new SheltersPanel(this));
        register("inventory", "Base Inventory", new InventoryPanel(this));
        register("sms", "Offline SMS Gateway", new OfflineSMSPanel(this));
        register("audit", "Audit Reports", new AuditPanel(this));
        register("settings", "System Settings", new SettingsPanel(this));

        switchModule("dashboard");
    }

    private void register(String id, String title, RefreshablePanel panel) {
        panels.put(id, panel);
        viewTitles.put(id, title);
        moduleCards.add((JComponent) panel, id);
    }

    private JPanel createCitizenPage() {
        JPanel page = new JPanel(new BorderLayout());

        citizenHeaderBar = new JPanel(new BorderLayout(16, 0));
        citizenHeaderBar.setBorder(new EmptyBorder(14, 24, 14, 24));
        JPanel brand = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        brand.setOpaque(false);
        JLabel logo = new JLabel(VectorIcons.of(VectorIcons.Kind.LOGO, 28, Color.WHITE));
        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        JLabel hTitle = new JLabel("SMART DISASTER RESPONSE SYSTEM");
        hTitle.setFont(FontManager.h2());
        hTitle.setForeground(Color.WHITE);
        hTitle.setBorder(new EmptyBorder(0, 0, 0, 12));
        JLabel hSub = new JLabel("Public Emergency Reporting Portal");
        hSub.setFont(FontManager.body());
        hSub.setForeground(new Color(0xCBD5E1));
        hSub.setBorder(new EmptyBorder(0, 0, 0, 12));
        titles.add(hTitle);
        titles.add(hSub);
        brand.add(logo);
        brand.add(titles);

        JPanel rightBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        rightBtns.setOpaque(false);
        ModernButton adminLoginBtn = new ModernButton("Admin Login", ModernButton.Variant.PRIMARY);
        adminLoginBtn.setName("admin-login-navigation");
        adminLoginBtn.addActionListener(e -> rootLayout.show(rootScreens, "login"));
        rightBtns.add(adminLoginBtn);

        citizenHeaderBar.add(brand, BorderLayout.WEST);
        citizenHeaderBar.add(rightBtns, BorderLayout.EAST);

        JComboBox<String> reporterRole = new JComboBox<>(new String[]{"Citizen", "Officer"});
        reporterRole.setName("citizen-reporter-role");
        JTextField location = new JTextField(26);
        location.setName("citizen-location-field");
        JComboBox<DisasterType> disasterType = new JComboBox<>(DisasterType.values());
        disasterType.setName("citizen-disaster-type");
        JSpinner trapped = new JSpinner(new SpinnerNumberModel(0, 0, 10000, 1));
        trapped.setName("citizen-trapped-count");
        JSpinner injured = new JSpinner(new SpinnerNumberModel(0, 0, 10000, 1));
        injured.setName("citizen-injured-count");
        JSpinner critical = new JSpinner(new SpinnerNumberModel(0, 0, 10000, 1));
        critical.setName("citizen-critical-count");
        JTextField phone = new JTextField(26);
        phone.setName("citizen-phone-field");
        installPhoneInputFilter(phone);
        phone.setToolTipText("Enter exactly 11 digits (e.g. 03001234567).");
        JTextField officerId = new JTextField(26);
        officerId.setName("officer-id-field");
        officerId.setToolTipText("Enter your officer ID (OFF-...).");
        JTextField officerToken = new JTextField(26);
        officerToken.setName("officer-auth-token-field");
        officerToken.setToolTipText("Enter your officer authorization token (AUTH-...).");
        JTextArea description = new JTextArea(4, 28);
        description.setName("citizen-description-field");
        description.setLineWrap(true);
        description.setWrapStyleWord(true);

        themedInputs.addAll(List.of(reporterRole, location, disasterType, trapped, injured,
                critical, phone, officerId, officerToken, description));

        JPanel fields = new JPanel(new GridBagLayout());
        fields.setOpaque(false);
        addFormField(fields, fieldGroup("Location / Area", location), 0, 0, 1);
        addFormField(fields, fieldGroup("Disaster Type", disasterType), 1, 0, 1);
        addFormField(fields, fieldGroup("People Trapped", trapped), 0, 1, 1);
        addFormField(fields, fieldGroup("People Injured", injured), 1, 1, 1);
        JPanel criticalGroup = fieldGroup("Critical Injuries (subset of injured)", critical);
        addFormField(fields, criticalGroup, 0, 2, 1);

        CardLayout reporterDetailsLayout = new CardLayout();
        JPanel reporterDetails = new JPanel(reporterDetailsLayout);
        reporterDetails.setOpaque(false);
        JPanel citizenCredentials = fieldGroup("Your Phone Number (11 digits)", phone);
        citizenCredentials.setMinimumSize(new Dimension(0, 0));
        reporterDetails.add(citizenCredentials, "Citizen");
        JPanel officerCredentials = new JPanel(new GridBagLayout());
        officerCredentials.setOpaque(false);
        officerCredentials.setMinimumSize(new Dimension(0, 0));
        addFormField(officerCredentials, fieldGroup("Officer ID", officerId), 0, 0, 1);
        addFormField(officerCredentials, fieldGroup("Authorization Token", officerToken), 1, 0, 1);
        reporterDetails.add(officerCredentials, "Officer");
        reporterDetails.setMinimumSize(new Dimension(400, 74));
        reporterDetails.setPreferredSize(new Dimension(400, 74));
        addFormField(fields, reporterDetails, 1, 2, 1);

        citizenDescScroll = new JScrollPane(description);
        citizenDescScroll.setPreferredSize(new Dimension(520, 96));
        addFormField(fields, fieldGroup("Incident Details", citizenDescScroll), 0, 3, 2);

        JTextArea feedback = new JTextArea("Your report is sent to the SDRS verification team.", 2, 36);
        feedback.setEditable(false);
        feedback.setFocusable(false);
        feedback.setLineWrap(true);
        feedback.setWrapStyleWord(true);
        feedback.setOpaque(false);
        feedback.setFont(FontManager.body());
        themedInputs.add(feedback);

        ModernButton submit = new ModernButton("Submit Emergency Report", ModernButton.Variant.SUCCESS);
        ModernButton submitSms = new ModernButton("Submit as Offline SMS", ModernButton.Variant.OUTLINE);
        submit.setName("citizen-online-submit");
        submitSms.setName("citizen-offline-sms-submit");
        feedback.setName("citizen-report-feedback");
        reporterRole.addActionListener(e -> {
            String role = (String) reporterRole.getSelectedItem();
            reporterDetailsLayout.show(reporterDetails, role == null ? "Citizen" : role);
            criticalGroup.setVisible(!"Officer".equals(role));
            submitSms.setVisible(!"Officer".equals(role));
            reporterDetails.revalidate();
            reporterDetails.repaint();
            fields.revalidate();
            fields.repaint();
            citizenCard.revalidate();
            citizenCard.repaint();
        });
        submit.addActionListener(e -> submitCitizenReport(false, reporterRole, location, disasterType,
                trapped, injured, critical, phone, officerId, officerToken, description, feedback, submit, submitSms));
        submitSms.addActionListener(e -> submitCitizenReport(true, reporterRole, location, disasterType,
                trapped, injured, critical, phone, officerId, officerToken, description, feedback, submit, submitSms));

        JPanel footer = new JPanel(new BorderLayout(12, 0));
        footer.setOpaque(false);
        footer.setBorder(new EmptyBorder(0, 0, 0, 28));
        footer.add(feedback, BorderLayout.CENTER);
        JPanel submitButtons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        submitButtons.setOpaque(false);
        submitButtons.setBorder(new EmptyBorder(0, 12, 0, 12));
        submitButtons.add(submit);
        submitButtons.add(submitSms);
        footer.add(submitButtons, BorderLayout.EAST);

        citizenCard = new RoundedPanel(new BorderLayout(0, 18));
        citizenCard.setBorder(new EmptyBorder(24, 28, 24, 28));
        JLabel formTitle = new JLabel("Report an Emergency");
        formTitle.setFont(FontManager.h1());
        formTitle.setBorder(new EmptyBorder(0, 0, 0, 10));
        primaryTextLabels.add(formTitle);
        JLabel intro = new JLabel("Provide accurate location and casualty details. False reporting reduces trust scores.");
        intro.setFont(FontManager.body());
        intro.setBorder(new EmptyBorder(0, 0, 0, 12));
        mutedTextLabels.add(intro);

        JPanel cardHead = new JPanel(new GridBagLayout());
        cardHead.setOpaque(false);
        cardHead.setBorder(new EmptyBorder(0, 0, 0, 28));
        JPanel cardIntro = new JPanel();
        cardIntro.setOpaque(false);
        cardIntro.setLayout(new BoxLayout(cardIntro, BoxLayout.Y_AXIS));
        cardIntro.add(formTitle);
        cardIntro.add(Box.createVerticalStrut(4));
        cardIntro.add(intro);
        JPanel roleSelector = fieldGroup("Reporting As", reporterRole);
        roleSelector.setPreferredSize(new Dimension(240, roleSelector.getPreferredSize().height));
        GridBagConstraints introConstraints = new GridBagConstraints();
        introConstraints.gridx = 0;
        introConstraints.gridy = 0;
        introConstraints.weightx = 1.0;
        introConstraints.fill = GridBagConstraints.HORIZONTAL;
        introConstraints.anchor = GridBagConstraints.NORTHWEST;
        cardHead.add(cardIntro, introConstraints);
        GridBagConstraints roleConstraints = new GridBagConstraints();
        roleConstraints.gridx = 1;
        roleConstraints.gridy = 0;
        roleConstraints.weightx = 0.0;
        roleConstraints.anchor = GridBagConstraints.NORTHEAST;
        roleConstraints.insets = new Insets(0, 16, 0, 0);
        cardHead.add(roleSelector, roleConstraints);

        citizenCard.add(cardHead, BorderLayout.NORTH);
        citizenCard.add(fields, BorderLayout.CENTER);
        citizenCard.add(footer, BorderLayout.SOUTH);
        citizenCard.setMinimumSize(new Dimension(0, 0));
        citizenCard.setPreferredSize(new Dimension(0, citizenCard.getPreferredSize().height));

        JPanel centerWrap = new JPanel(new GridBagLayout());
        centerWrap.setOpaque(false);
        centerWrap.setBorder(new EmptyBorder(24, 30, 24, 30));
        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = 0;
        gc.gridy = 0;
        gc.weightx = 1.0;
        gc.fill = GridBagConstraints.HORIZONTAL;
        gc.anchor = GridBagConstraints.NORTH;
        centerWrap.add(citizenCard, gc);

        citizenScroll = new JScrollPane(centerWrap,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        citizenScroll.setBorder(null);

        page.add(citizenHeaderBar, BorderLayout.NORTH);
        page.add(citizenScroll, BorderLayout.CENTER);
        return page;
    }

    private JPanel createAdminLoginPage() {
        JPanel page = new JPanel(new BorderLayout());

        loginHeaderBar = new JPanel(new BorderLayout(16, 0));
        loginHeaderBar.setBorder(new EmptyBorder(14, 24, 14, 24));
        JPanel brand = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        brand.setOpaque(false);
        brand.add(new JLabel(VectorIcons.of(VectorIcons.Kind.LOGO, 28, Color.WHITE)));
        JLabel hTitle = new JLabel("SDRS ADMINISTRATOR ACCESS");
        hTitle.setFont(FontManager.h2());
        hTitle.setForeground(Color.WHITE);
        brand.add(hTitle);

        ModernButton backBtn = new ModernButton("Back to Citizen Portal", ModernButton.Variant.OUTLINE);
        backBtn.setName("admin-back-citizen");
        backBtn.addActionListener(e -> rootLayout.show(rootScreens, "citizen"));
        loginHeaderBar.add(brand, BorderLayout.WEST);
        loginHeaderBar.add(backBtn, BorderLayout.EAST);

        JTextField username = new JTextField(24);
        JPasswordField password = new JPasswordField(24);
        password.setName("admin-password-field");
        themedInputs.add(username);
        themedInputs.add(password);

        char maskedEchoChar = password.getEchoChar();
        JToggleButton passwordToggle = new JToggleButton(
                VectorIcons.of(VectorIcons.Kind.EYE, 18, ThemeManager.getInstance().mutedText()));
        passwordToggle.setSelectedIcon(
                VectorIcons.of(VectorIcons.Kind.EYE_OFF, 18, ThemeManager.getInstance().mutedText()));
        passwordToggle.setName("admin-password-toggle");
        passwordToggle.setToolTipText("Show password");
        passwordToggle.setOpaque(false);
        passwordToggle.setBorderPainted(false);
        passwordToggle.setContentAreaFilled(false);
        passwordToggle.setFocusPainted(false);
        passwordToggle.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        passwordToggle.addActionListener(e -> {
            boolean showPassword = passwordToggle.isSelected();
            password.setEchoChar(showPassword ? (char) 0 : maskedEchoChar);
            passwordToggle.setToolTipText(showPassword ? "Hide password" : "Show password");
        });
        themedInputs.add(passwordToggle);

        JPanel passwordContainer = new JPanel(new BorderLayout(6, 0));
        passwordContainer.setOpaque(false);
        passwordContainer.add(password, BorderLayout.CENTER);
        passwordContainer.add(passwordToggle, BorderLayout.EAST);

        JTextArea feedback = new JTextArea("Sign in with administrator credentials from your local .env configuration.", 2, 32);
        feedback.setEditable(false);
        feedback.setFocusable(false);
        feedback.setLineWrap(true);
        feedback.setWrapStyleWord(true);
        feedback.setOpaque(false);
        feedback.setFont(FontManager.body());

        ModernButton loginBtn = new ModernButton("Sign In to Command Center", ModernButton.Variant.PRIMARY);
        Runnable attemptLogin = () -> {
            char[] entered = password.getPassword();
            try {
                AdminAuthService.AuthResult res = authService.authenticate(username.getText(), entered);
                if (res.authenticated()) {
                    adminSignedIn = true;
                    headerPanel.setAdminUsername(username.getText());
                    feedback.setForeground(ThemeManager.getInstance().success());
                    feedback.setText("Signed in.");
                    logActivity("Admin signed in", "Security", "OK");
                    refreshAll();
                    rootLayout.show(rootScreens, "admin");
                } else {
                    feedback.setForeground(ThemeManager.getInstance().danger());
                    feedback.setText(res.message());
                    logActivity("Failed admin login attempt", "Security", "WARNING");
                }
            } catch (IllegalStateException ex) {
                feedback.setForeground(ThemeManager.getInstance().danger());
                feedback.setText(ex.getMessage());
            } finally {
                Arrays.fill(entered, '\0');
                password.setText("");
                password.setEchoChar(maskedEchoChar);
                passwordToggle.setSelected(false);
                passwordToggle.setToolTipText("Show password");
            }
        };
        loginBtn.addActionListener(e -> attemptLogin.run());
        password.addActionListener(e -> attemptLogin.run());

        JPanel form = new JPanel();
        form.setOpaque(false);
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
        form.add(fieldGroup("Username", username));
        form.add(Box.createVerticalStrut(14));
        form.add(fieldGroup("Password", passwordContainer));

        JPanel footer = new JPanel(new BorderLayout(12, 0));
        footer.setOpaque(false);
        footer.add(feedback, BorderLayout.CENTER);
        footer.add(loginBtn, BorderLayout.EAST);

        loginCard = new RoundedPanel(new BorderLayout(0, 18));
        loginCard.setBorder(new EmptyBorder(26, 28, 26, 28));
        loginCard.setPreferredSize(new Dimension(480, 340));

        JLabel title = new JLabel("Command Center Sign In");
        title.setFont(FontManager.h1());
        primaryTextLabels.add(title);
        JLabel sub = new JLabel("Protected by failed-attempt lockout and local environment credentials");
        sub.setFont(FontManager.body());
        mutedTextLabels.add(sub);

        JPanel cardHead = new JPanel();
        cardHead.setOpaque(false);
        cardHead.setLayout(new BoxLayout(cardHead, BoxLayout.Y_AXIS));
        cardHead.add(title);
        cardHead.add(Box.createVerticalStrut(4));
        cardHead.add(sub);

        loginCard.add(cardHead, BorderLayout.NORTH);
        loginCard.add(form, BorderLayout.CENTER);
        loginCard.add(footer, BorderLayout.SOUTH);

        JPanel centered = new JPanel(new GridBagLayout());
        centered.setOpaque(false);
        centered.add(loginCard);

        page.add(loginHeaderBar, BorderLayout.NORTH);
        page.add(centered, BorderLayout.CENTER);
        return page;
    }

    private void logoutAdmin() {
        runAsync("Save & Sign Out", "System", app::saveData, () -> {
            adminSignedIn = false;
            logActivity("Admin signed out; data saved", "Security", "OK");
            rootLayout.show(rootScreens, "citizen");
        });
    }

    private void submitCitizenReport(boolean offlineSms, JComboBox<String> reporterRole, JTextField location,
                                     JComboBox<DisasterType> disasterType,
                                     JSpinner trapped, JSpinner injured, JSpinner critical,
                                     JTextField phone, JTextField officerId, JTextField officerToken,
                                     JTextArea description, JTextArea feedback,
                                     ModernButton submit, ModernButton submitSms) {
        submit.setEnabled(false);
        submitSms.setEnabled(false);
        feedback.setForeground(ThemeManager.getInstance().mutedText());
        feedback.setText(offlineSms ? "Buffering offline SMS report..." : "Submitting report...");

        String loc = location.getText();
        DisasterType type = (DisasterType) disasterType.getSelectedItem();
        int trappedCount = (Integer) trapped.getValue();
        int injuredCount = (Integer) injured.getValue();
        int criticalCount = (Integer) critical.getValue();
        String reporterPhone = phone.getText();
        String reportRole = (String) reporterRole.getSelectedItem();
        String reportOfficerId = officerId.getText();
        String reportOfficerToken = officerToken.getText();
        String reportDetails = description.getText();

        new SwingWorker<IncidentReportReceipt, Void>() {
            @Override
            protected IncidentReportReceipt doInBackground() throws Exception {
                if ("Officer".equals(reportRole)) {
                    if (offlineSms) {
                        throw new IllegalArgumentException("Officer reports cannot be submitted as citizen SMS.");
                    }
                    return acceptOfficerReport(loc, type, trappedCount, injuredCount,
                            reportOfficerId, reportOfficerToken, reportDetails);
                }
                return offlineSms
                        ? acceptCitizenSmsReport(loc, type, trappedCount, injuredCount, criticalCount,
                        reporterPhone, reportDetails)
                        : acceptCitizenReport(loc, type, trappedCount, injuredCount, criticalCount,
                        reporterPhone, reportDetails);
            }

            @Override
            protected void done() {
                submit.setEnabled(true);
                submitSms.setEnabled(true);
                try {
                    IncidentReportReceipt receipt = get();
                    String ref = receipt.alert().getAlertId();
                    ThemeManager tm = ThemeManager.getInstance();
                    feedback.setForeground(tm.success());
                    feedback.setText(receipt.offlineSms()
                            ? "Offline SMS queued. Reference: " + ref
                            + ". Incident saved for dispatch; verification continues after network sync."
                            : ("Officer".equals(reportRole) ? "Officer report received. Reference: " : "Report received. Reference: ") + ref
                            + ". Your incident is saved and awaiting review and manual dispatch.");
                    location.setText("");
                    trapped.setValue(0);
                    injured.setValue(0);
                    critical.setValue(0);
                    phone.setText("");
                    officerId.setText("");
                    officerToken.setText("");
                    description.setText("");
                    logActivity((offlineSms ? "Offline SMS report queued ("
                            : "Officer".equals(reportRole) ? "Officer report submitted (" : "Citizen SOS submitted (")
                            + ref + ")", "Public Portal", offlineSms ? "QUEUED" : "VERIFIED");
                    notifyIncidentReport(receipt.alert());
                    refreshAll();
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    feedback.setForeground(ThemeManager.getInstance().danger());
                    feedback.setText("Report not submitted: " + errorText(cause));
                }
            }
        }.execute();
    }

    private IncidentReportReceipt acceptOfficerReport(String location, DisasterType disasterType,
                                                      int trapped, int injured, String officerId,
                                                      String authToken, String description) throws Exception {
        String locationName = ValidationUtils.sanitizeText(location);
        String reportOfficerId = ValidationUtils.sanitizeText(officerId);
        String reportAuthToken = ValidationUtils.sanitizeText(authToken);
        String reportDetails = ValidationUtils.sanitizeText(description);
        if (locationName.isEmpty()) throw new IllegalArgumentException("Enter the incident location.");
        if (disasterType == null) throw new IllegalArgumentException("Select the disaster type.");
        if (trapped < 0 || injured < 0) throw new IllegalArgumentException("Casualty counts cannot be negative.");
        if (reportDetails.isEmpty()) throw new IllegalArgumentException("Describe what happened.");
        if (!reportOfficerId.startsWith("OFF-")) {
            throw new IllegalArgumentException("Enter a valid officer ID beginning with OFF-.");
        }
        if (!reportAuthToken.startsWith("AUTH-") || reportAuthToken.length() < 8) {
            throw new IllegalArgumentException("Enter a valid officer authorization token.");
        }

        DisasterZone zone = app.getZones().stream()
                .filter(candidate -> candidate.getZoneName().equalsIgnoreCase(locationName))
                .findFirst().orElse(null);
        boolean newLocation = zone == null;
        if (newLocation) {
            zone = new DisasterZone("OFFICER-" + UUID.randomUUID(), locationName,
                    disasterType, terrainFor(disasterType), WeatherType.CLEAR,
                    0, 0, 0, 5, 0, 10.0, ZoneStatus.ACTIVE);
            app.addZone(zone);
        }

        OfficerAlert alert = new OfficerAlert(IdGenerator.nextAlertId(), zone.getZoneId(),
                disasterType, trapped, injured, reportOfficerId, reportAuthToken);
        AlertStatus status = app.getVerificationEngine().verifyAlert(alert);
        if (status == AlertStatus.REJECTED && newLocation) {
            zone.setZoneStatus(ZoneStatus.RESOLVED);
        } else if (status != AlertStatus.REJECTED && (newLocation || status == AlertStatus.VERIFIED)) {
            zone.setDisasterType(disasterType);
        }
        app.getDispatchCenter().refreshPriorityQueue();
        app.saveData();
        return new IncidentReportReceipt(alert, false);
    }

    private IncidentReportReceipt acceptCitizenSmsReport(String location, DisasterType disasterType,
                                                         int trapped, int injured, int critical,
                                                         String phone, String description) throws Exception {
        String locationName = ValidationUtils.sanitizeText(location);
        String reporterPhone = phone == null ? "" : phone.trim();
        String reportDetails = ValidationUtils.sanitizeText(description);
        if (locationName.isEmpty()) throw new IllegalArgumentException("Enter the incident location.");
        if (disasterType == null) throw new IllegalArgumentException("Select the disaster type.");
        if (!ValidationUtils.isValidPhone(reporterPhone)) {
            throw new IllegalArgumentException("Enter exactly 11 digits for the phone number.");
        }
        if (trapped < 0 || injured < 0 || critical < 0) {
            throw new IllegalArgumentException("Casualty counts cannot be negative.");
        }
        if (critical > injured) {
            throw new IllegalArgumentException("Critical injuries cannot exceed injured civilians.");
        }
        if (reportDetails.isEmpty()) throw new IllegalArgumentException("Describe what happened.");
        ReporterProfile reporter = app.getReporters().get(reporterPhone);
        if (reporter != null && reporter.isBlacklisted()) {
            throw new IllegalArgumentException("This phone number is blocked from submitting reports.");
        }

        DisasterZone zone = app.getZones().stream()
                .filter(candidate -> candidate.getZoneName().equalsIgnoreCase(locationName))
                .findFirst().orElse(null);
        boolean newLocation = zone == null;
        if (newLocation) {
            zone = new DisasterZone("CITIZEN-" + UUID.randomUUID(), locationName,
                    disasterType, terrainFor(disasterType), WeatherType.CLEAR,
                    0, 0, 0, 5, 0, 10.0, ZoneStatus.ACTIVE);
            app.addZone(zone);
        }

        String encodedDetails = Base64.getUrlEncoder().withoutPadding().encodeToString(
                reportDetails.getBytes(StandardCharsets.UTF_8));
        String packet = "SOS#" + zone.getZoneId() + "#" + disasterType.name()
                + "#TRAPPED:" + trapped + "#INJURED:" + injured + "#CRITICAL:" + critical
                + "#DETAILS64:" + encodedDetails + "#USER:" + reporterPhone;
        var alert = app.getSmsBuffer().receiveRawSMS(packet, app.getZones().stream()
                .collect(java.util.stream.Collectors.toMap(DisasterZone::getZoneId, z -> z)));
        if (newLocation || alert.getAlertStatus() == AlertStatus.VERIFIED) {
            zone.setDisasterType(disasterType);
        }
        zone.setTrappedCount(Math.max(zone.getTrappedCount(), trapped));
        zone.setInjuredCount(Math.max(zone.getInjuredCount(), injured));
        zone.setCriticalInjuryCount(Math.max(zone.getCriticalInjuryCount(), critical));
        zone.setZoneStatus(ZoneStatus.ACTIVE);
        app.getDispatchCenter().refreshPriorityQueue();
        app.saveData();
        return new IncidentReportReceipt(alert, true);
    }

    private IncidentReportReceipt acceptCitizenReport(String location, DisasterType disasterType,
                                                      int trapped, int injured, int critical,
                                                      String phone, String description) throws Exception {
        String locationName = ValidationUtils.sanitizeText(location);
        String reporterPhone = phone == null ? "" : phone.trim();
        String reportMessage = ValidationUtils.sanitizeText(description);
        if (locationName.isEmpty()) {
            throw new IllegalArgumentException("Enter the incident location.");
        }
        if (disasterType == null) {
            throw new IllegalArgumentException("Select the disaster type.");
        }
        if (!ValidationUtils.isValidPhone(reporterPhone)) {
            throw new IllegalArgumentException("Enter exactly 11 digits for the phone number.");
        }
        if (trapped < 0 || injured < 0 || critical < 0) {
            throw new IllegalArgumentException("Casualty counts cannot be negative.");
        }
        if (critical > injured) {
            throw new IllegalArgumentException("Critical injuries cannot exceed injured civilians.");
        }
        if (reportMessage.isEmpty()) {
            throw new IllegalArgumentException("Describe what happened.");
        }

        ReporterProfile reporter = app.getReporters().get(reporterPhone);
        if (reporter != null && reporter.isBlacklisted()) {
            throw new IllegalArgumentException("This phone number is blocked from submitting reports.");
        }

        DisasterZone zone = app.getZones().stream()
                .filter(candidate -> candidate.getZoneName().equalsIgnoreCase(locationName))
                .findFirst().orElse(null);
        boolean newLocation = zone == null;
        if (newLocation) {
            zone = new DisasterZone("CITIZEN-" + UUID.randomUUID(), locationName,
                    disasterType, terrainFor(disasterType), WeatherType.CLEAR,
                    0, 0, 0, 5, 0, 10.0, ZoneStatus.ACTIVE);
            app.addZone(zone);
        }

        CitizenSOSAlert alert = new CitizenSOSAlert(IdGenerator.nextAlertId(), zone.getZoneId(),
                disasterType, trapped, injured, reporterPhone, reportMessage);
        AlertStatus reportStatus = app.getVerificationEngine().verifyAlert(alert);
        if (reportStatus == AlertStatus.REJECTED) {
            if (newLocation) {
                zone.setZoneStatus(ZoneStatus.RESOLVED);
            }
        } else {
            if (newLocation || reportStatus == AlertStatus.VERIFIED) {
                zone.setDisasterType(disasterType);
            }
            zone.setTrappedCount(Math.max(zone.getTrappedCount(), trapped));
            zone.setInjuredCount(Math.max(zone.getInjuredCount(), injured));
            zone.setCriticalInjuryCount(Math.max(zone.getCriticalInjuryCount(), critical));
            zone.setZoneStatus(ZoneStatus.ACTIVE);
        }
        app.getDispatchCenter().refreshPriorityQueue();
        app.saveData();
        return new IncidentReportReceipt(alert, false);
    }

    private TerrainType terrainFor(DisasterType type) {
        return switch (type) {
            case FLOOD -> TerrainType.FLOODED;
            case EARTHQUAKE, BUILDING_COLLAPSE -> TerrainType.RUBBLE;
            case SEVERE_STORM -> TerrainType.COASTAL;
            case LANDSLIDE -> TerrainType.MOUNTAINOUS;
            case FIRE -> TerrainType.URBAN;
        };
    }

    private void showNotificationsDialog() {
        if (!pendingDispatchNotifications.isEmpty()) {
            promptDispatchForIncident(pendingDispatchNotifications.values().iterator().next());
            return;
        }

        List<String> notes = new ArrayList<>();
        for (DisasterZone z : app.getZones()) {
            if (z.needsRescue() && z.calculateSeverityScore() >= 50.0) {
                notes.add(String.format("[HIGH SEVERITY] %s (%s) - Score %.1f | Trapped: %d, Injured: %d",
                        z.getZoneId(), z.getZoneName(), z.calculateSeverityScore(), z.getTrappedCount(), z.getInjuredCount()));
            }
        }
        for (AlertSource a : app.getVerificationEngine().getAlertHistory()) {
            if (a.getAlertStatus() == AlertStatus.SUSPICIOUS || a.getAlertStatus() == AlertStatus.UNVERIFIED) {
                notes.add(String.format("[ALERT %s] %s in %s - %s",
                        a.getAlertStatus(), a.getAlertId(), a.getZoneId(), a.getVerificationNote()));
            }
        }
        for (String warn : app.getInventoryService().getLowStockWarnings()) {
            notes.add("[INVENTORY] " + warn);
        }
        if (app.getSmsBuffer().getPendingCount() > 0) {
            notes.add("[OFFLINE SMS] " + app.getSmsBuffer().getPendingCount() + " packet(s) waiting in queue");
        }
        String text = notes.isEmpty()
                ? "All clear! No pending critical notifications or low-stock alerts."
                : String.join("\n", notes);
        PanelSupport.showDetailsDialog(frame, "System Notifications (" + notes.size() + ")", text);
    }

    private void promptDispatchForIncident(PendingIncidentNotification notification) {
        AlertSource alert = notification.alert();
        DisasterZone zone = app.getZones().stream()
                .filter(candidate -> candidate.getZoneId().equals(alert.getZoneId()))
                .findFirst().orElse(null);
        if (zone == null || !zone.needsRescue()) {
            pendingDispatchNotifications.remove(alert.getZoneId());
            refreshAll();
            return;
        }

        String reportSummary = notification.reportCount() == 1
                ? "1 report"
                : notification.reportCount() + " reports";
        String details = String.format(
                "A new %s incident notification needs your decision.\n\n"
                        + "Reports in this area: %s\n"
                        + "Incident: %s (%s)\nDisaster: %s\nTrapped: %d\nInjured: %d\n"
                        + "Verification: %s\n\n"
                        + "Dispatch one rescue team to address all reports for this area?",
                alert.getSourceType(), reportSummary, zone.getZoneName(), zone.getZoneId(), alert.getDisasterType(),
                zone.getTrappedCount(), zone.getInjuredCount(), alert.getAlertStatus());
        Object[] options = {"Dispatch rescue team", "Do not dispatch"};
        int choice = showThemedOptionDialog("New Incident Report", details, options);
        if (choice == JOptionPane.CLOSED_OPTION) return;

        pendingDispatchNotifications.remove(alert.getZoneId());
        refreshAll();
        if (choice == 0) {
            dispatchingZoneIds.add(zone.getZoneId());
            final String[] result = new String[1];
            runAsync("Dispatch " + zone.getZoneId(), "Incident Notifications", () -> {
                try {
                    Mission mission = app.getDispatchCenter().dispatchZone(zone);
                    result[0] = formatDispatchDecisionResult(mission);
                    app.saveData();
                } finally {
                    SwingUtilities.invokeLater(() -> dispatchingZoneIds.remove(zone.getZoneId()));
                }
            }, () -> {
                refreshAll();
                showMessage("Dispatch Decision", result[0]);
            });
        } else {
            logActivity("Dispatch declined for incident " + zone.getZoneId(),
                    "Incident Notifications", "DECLINED");
        }
    }

    private String formatDispatchDecisionResult(Mission mission) {
        String result = String.format("Mission %s: %s\nPeople rescued: %d\nInjured patients transported: %d",
                mission.getMissionId(), mission.getMissionStatus(),
                mission.getRescuedCount(), mission.getTransportedInjuredCount());
        if (mission.getMissionStatus() != MissionStatus.ON_HOLD) return result;

        String requirement;
        try {
            requirement = app.getDispatchCenter().getMissionRestockPlan(mission.getMissionId()).toDisplayText();
        } catch (HospitalCapacityExceededException | ShelterCapacityExceededException
                 | InsufficientFuelException | NoUnitAvailableException | IllegalStateException e) {
            requirement = e.getMessage();
        }
        return result + "\n\n" + requirement
                + "\nThe rescue team will automatically dispatch again as soon as the required resources and capacity are available.";
    }

    @Override
    public void notifyIncidentReport(AlertSource alert) {
        if (alert == null || alert.getAlertStatus() == AlertStatus.REJECTED) return;
        DisasterZone zone = app.getZones().stream()
                .filter(candidate -> candidate.getZoneId().equals(alert.getZoneId()))
                .findFirst().orElse(null);
        if (zone == null || !zone.needsRescue()) return;
        boolean missionAlreadyStarted = app.getDispatchCenter().getMissionHistory().stream()
                .anyMatch(mission -> mission.getDisasterZone() == zone
                        && mission.getMissionStatus() != MissionStatus.COMPLETED
                        && mission.getMissionStatus() != MissionStatus.CANCELLED);
        if (!missionAlreadyStarted && !dispatchingZoneIds.contains(zone.getZoneId())) {
            PendingIncidentNotification existing = pendingDispatchNotifications.get(zone.getZoneId());
            int reportCount = existing == null ? 1 : existing.reportCount() + 1;
            pendingDispatchNotifications.put(zone.getZoneId(),
                    new PendingIncidentNotification(alert, reportCount));
        }
    }

    

    @Override
    public SDRSApplication getApp() { return app; }

    @Override
    public JFrame getFrame() { return frame; }

    @Override
    public void runSync(String actionName, String module, ThrowingTask task) {
        try {
            task.run();
            logActivity(actionName, module, "COMPLETED");
            refreshAll();
        } catch (Exception e) {
            logActivity(actionName + " (" + errorText(e) + ")", module, "FAILED");
            showError(actionName + " Failed", e);
        }
    }

    @Override
    public void runAsync(String actionName, String module, ThrowingTask backgroundTask, Runnable onEdtSuccess) {
        headerPanel.setBusy(true, actionName + "...");
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                backgroundTask.run();
                return null;
            }

            @Override
            protected void done() {
                headerPanel.setBusy(false, "");
                try {
                    get();
                    logActivity(actionName, module, "COMPLETED");
                    if (onEdtSuccess != null) {
                        onEdtSuccess.run();
                    } else {
                        refreshAll();
                    }
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    logActivity(actionName + " (" + errorText(cause) + ")", module, "FAILED");
                    showError(actionName + " Failed", cause);
                    refreshAll();
                }
            }
        }.execute();
    }

    @Override
    public void logActivity(String activity, String module, String status) {
        activityEntries.add(new ActivityEntry(activity, module, TimeUtils.nowFormatted(), status));
    }

    @Override
    public List<ActivityEntry> getActivities() {
        return List.copyOf(activityEntries);
    }

    @Override
    public void clearActivities() {
        activityEntries.clear();
    }

    @Override
    public void refreshAll() {
        Runnable task = () -> {
            RefreshablePanel current = panels.get(activeViewId);
            if (current != null) {
                current.refreshData();
            }
            if (!"dashboard".equals(activeViewId) && panels.containsKey("dashboard")) {
                panels.get("dashboard").refreshData();
            }
            updateHeaderAndFooter();
        };
        if (SwingUtilities.isEventDispatchThread()) {
            task.run();
        } else {
            SwingUtilities.invokeLater(task);
        }
    }

    private void refreshActivePanel() {
        RefreshablePanel current = panels.get(activeViewId);
        if (current != null) {
            current.refreshData();
        }
    }

    private void updateHeaderAndFooter() {
        long activeZones = app.getZones().stream().filter(DisasterZone::needsRescue).count();
        long pendingAlerts = app.getVerificationEngine().getAlertHistory().stream()
                .filter(a -> a.getAlertStatus() == AlertStatus.SUSPICIOUS || a.getAlertStatus() == AlertStatus.UNVERIFIED)
                .count();
        int notifCount = (int) (pendingAlerts
                + pendingDispatchNotifications.size()
                + app.getInventoryService().getLowStockWarnings().size()
                + (app.getSmsBuffer().getPendingCount() > 0 ? 1 : 0));
        if (headerPanel != null) {
            headerPanel.setNotificationCount(notifCount);
        }
        if (footerStatusLabel != null) {
            footerStatusLabel.setText(String.format(
                    "Active Zones: %d  |  Fleet Units: %d  |  Pending SMS: %d (%s)",
                    activeZones, app.getFleet().size(), app.getSmsBuffer().getPendingCount(),
                    app.getSmsBuffer().isNetworkOnline() ? "ONLINE" : "OFFLINE"));
        }
    }

    @Override
    public void navigateTo(String viewId) {
        switchModule(viewId);
    }

    @Override
    public String getGlobalSearch() {
        return headerPanel == null ? "" : headerPanel.getSearchQuery();
    }

    @Override
    public void showMessage(String title, String message) {
        showTextDialog(title, message, JOptionPane.INFORMATION_MESSAGE);
    }

    @Override
    public void showError(String title, Throwable error) {
        showTextDialog(title, errorText(error), JOptionPane.ERROR_MESSAGE);
    }

    private void showTextDialog(String title, String message, int messageType) {
        ThemeManager tm = ThemeManager.getInstance();
        String text = message == null ? "" : message;
        JTextArea area = createDialogTextArea(text);
        JScrollPane scrollPane = createDialogScrollPane(area);
        JOptionPane.showMessageDialog(frame, scrollPane, title, messageType);
    }

    private int showThemedOptionDialog(String title, String message, Object[] options) {
        JTextArea area = createDialogTextArea(message);
        JScrollPane scrollPane = createDialogScrollPane(area);
        return JOptionPane.showOptionDialog(frame, scrollPane, title,
                JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE,
                null, options, options[0]);
    }

    private JTextArea createDialogTextArea(String text) {
        ThemeManager tm = ThemeManager.getInstance();
        int rows = 0;
        for (String line : text.split("\\R", -1)) {
            rows += Math.max(1, (line.length() + 69) / 70);
        }

        JTextArea area = new JTextArea(text, Math.min(12, Math.max(2, rows)), 72);
        area.setEditable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setFont(FontManager.body());
        area.setForeground(tm.text());
        area.setBackground(tm.surface());
        area.setBorder(new EmptyBorder(8, 10, 8, 10));
        area.setCaretPosition(0);
        return area;
    }

    private JScrollPane createDialogScrollPane(JTextArea area) {
        ThemeManager tm = ThemeManager.getInstance();
        JScrollPane scrollPane = new JScrollPane(area);
        int height = Math.min(320, Math.max(72, area.getPreferredSize().height + 12));
        scrollPane.setPreferredSize(new Dimension(640, height));
        tm.styleScrollPane(scrollPane);
        return scrollPane;
    }

    @Override
    public void onThemeChanged(ThemeManager.ThemeMode mode) {
        applyThemeToAll();
    }

    @Override
    public void applyThemeToAll() {
        ThemeManager tm = ThemeManager.getInstance();
        frame.getContentPane().setBackground(tm.bg());
        rootScreens.setBackground(tm.bg());
        moduleCards.setBackground(tm.bg());

        if (citizenPage != null) {
            citizenPage.setBackground(tm.bg());
            citizenHeaderBar.setBackground(tm.primary());
            citizenScroll.getViewport().setBackground(tm.bg());
            citizenScroll.setBackground(tm.bg());
            tm.styleScrollBar(citizenScroll.getVerticalScrollBar());
            tm.styleScrollPane(citizenDescScroll);
            citizenCard.repaint();
        }
        if (loginPage != null) {
            loginPage.setBackground(tm.bg());
            loginHeaderBar.setBackground(tm.primary());
            loginCard.repaint();
        }
        for (JComponent input : themedInputs) {
            tm.styleInput(input);
        }
        for (JLabel lbl : primaryTextLabels) {
            lbl.setForeground(tm.text());
        }
        for (JLabel lbl : mutedTextLabels) {
            lbl.setForeground(tm.mutedText());
        }

        if (sidebar != null) sidebar.applyTheme();
        if (headerPanel != null) headerPanel.applyTheme();
        if (adminShell != null) adminShell.setBackground(tm.bg());
        if (footerStatusLabel != null) {
            footerStatusLabel.setOpaque(true);
            footerStatusLabel.setBackground(tm.surface());
            footerStatusLabel.setForeground(tm.mutedText());
            footerStatusLabel.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(1, 0, 0, 0, tm.border()),
                    new EmptyBorder(6, 18, 6, 18)));
        }

        for (RefreshablePanel p : panels.values()) {
            p.applyTheme();
        }
        refreshActivePanel();
        frame.repaint();
    }

    

    private JPanel fieldGroup(String labelText, JComponent input) {
        JPanel group = new JPanel(new BorderLayout(0, 6));
        group.setOpaque(false);
        JLabel label = new JLabel(labelText);
        label.setFont(FontManager.label());
        primaryTextLabels.add(label);
        group.add(label, BorderLayout.NORTH);
        group.add(input, BorderLayout.CENTER);
        return group;
    }

    private void addFormField(JPanel fields, JPanel group, int column, int row, int width) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = column;
        c.gridy = row;
        c.gridwidth = width;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.anchor = GridBagConstraints.NORTH;
        c.insets = new Insets(0, 8, 14, 8);
        fields.add(group, c);
    }

    private void installPhoneInputFilter(JTextField phone) {
        ((AbstractDocument) phone.getDocument()).setDocumentFilter(new DocumentFilter() {
            @Override
            public void insertString(FilterBypass bypass, int offset, String text, AttributeSet attributes)
                    throws BadLocationException {
                replace(bypass, offset, 0, text, attributes);
            }

            @Override
            public void replace(FilterBypass bypass, int offset, int length, String text,
                                AttributeSet attributes) throws BadLocationException {
                String current = bypass.getDocument().getText(0, bypass.getDocument().getLength());
                String inserted = text == null ? "" : text;
                String candidate = current.substring(0, offset) + inserted + current.substring(offset + length);
                if (candidate.matches("\\d{0,11}")) {
                    bypass.replace(offset, length, inserted, attributes);
                }
            }
        });
    }

    private String errorText(Throwable error) {
        Throwable cause = error;
        while (cause != null && cause.getCause() != null
                && cause.getCause() != cause
                && cause.getClass().getName().equals("java.util.concurrent.ExecutionException")) {
            cause = cause.getCause();
        }
        if (cause == null) {
            return "An unexpected error occurred. Please try again or contact your system administrator.";
        }
        String message = cause.getMessage();
        if (cause instanceof IllegalArgumentException || cause instanceof IllegalStateException
                || cause.getClass().getPackageName().startsWith("com.sdrs.exceptions")) {
            if (message != null && !message.isBlank()) {
                return message;
            }
        }
        if (cause instanceof java.io.IOException) {
            return "SDRS could not access the requested data file. Check file permissions and try again.";
        }
        if (cause instanceof SecurityException) {
            return "The operation was blocked by a security restriction. Contact your system administrator.";
        }
        return "An unexpected error occurred. Please try again or contact your system administrator.";
    }
}
