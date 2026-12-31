package com.sdrs.ui.components;

import com.sdrs.ui.theme.FontManager;
import com.sdrs.ui.theme.ThemeManager;
import com.sdrs.ui.theme.UIConstants;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

 

 
public class Sidebar extends JPanel {
    public record NavItem(String id, String label, VectorIcons.Kind icon) {}

    private final Consumer<String> onSelect;
    private final JPanel navContainer = new JPanel();
    private final JLabel brandLabel = new JLabel("SDRS");
    private final JLabel subBrandLabel = new JLabel("COMMAND");
    private final JButton collapseBtn = new JButton();
    private final Map<String, NavButton> buttons = new LinkedHashMap<>();
    private final List<JLabel> groupHeaders = new ArrayList<>();
    private boolean collapsed = false;
    private String activeId = "dashboard";

    public Sidebar(Consumer<String> onSelect) {
        this.onSelect = onSelect;
        setLayout(new BorderLayout());
        setPreferredSize(new Dimension(UIConstants.SIDEBAR_EXPANDED_WIDTH, 0));

        
        JPanel top = new JPanel(new BorderLayout(10, 0));
        top.setOpaque(false);
        top.setBorder(new EmptyBorder(16, 16, 14, 12));

        JPanel brandLeft = new JPanel(new BorderLayout(10, 0));
        brandLeft.setOpaque(false);
        JLabel logo = new JLabel(VectorIcons.of(VectorIcons.Kind.LOGO, 26, Color.WHITE));
        JPanel brandText = new JPanel();
        brandText.setOpaque(false);
        brandText.setLayout(new BoxLayout(brandText, BoxLayout.Y_AXIS));
        brandLabel.setFont(FontManager.h2());
        brandLabel.setForeground(Color.WHITE);
        subBrandLabel.setFont(FontManager.sectionTag());
        subBrandLabel.setForeground(UIConstants.SIDEBAR_MUTED);
        brandText.add(brandLabel);
        brandText.add(subBrandLabel);
        brandLeft.add(logo, BorderLayout.WEST);
        brandLeft.add(brandText, BorderLayout.CENTER);

        collapseBtn.setIcon(VectorIcons.of(VectorIcons.Kind.MENU, 18, Color.WHITE));
        collapseBtn.setToolTipText("Collapse / Expand Sidebar");
        collapseBtn.setFocusPainted(false);
        collapseBtn.setBorderPainted(false);
        collapseBtn.setContentAreaFilled(false);
        collapseBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        collapseBtn.addActionListener(e -> toggleCollapsed());

        top.add(brandLeft, BorderLayout.CENTER);
        top.add(collapseBtn, BorderLayout.EAST);

        navContainer.setOpaque(false);
        navContainer.setLayout(new BoxLayout(navContainer, BoxLayout.Y_AXIS));
        navContainer.setBorder(new EmptyBorder(4, 10, 16, 10));

        buildNavigation();

        JScrollPane scroll = new JScrollPane(navContainer,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(null);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        ThemeManager.getInstance().styleScrollBar(scroll.getVerticalScrollBar());

        add(top, BorderLayout.NORTH);
        add(scroll, BorderLayout.CENTER);
        applyTheme();
    }

    private void buildNavigation() {
        addGroup("OVERVIEW", List.of(
                new NavItem("dashboard", "Dashboard", VectorIcons.Kind.DASHBOARD)
        ));
        addGroup("DISASTER MANAGEMENT", List.of(
                new NavItem("zones", "Disaster Zones", VectorIcons.Kind.ZONES),
                new NavItem("alerts", "Alerts", VectorIcons.Kind.ALERTS),
                new NavItem("verification", "Verification", VectorIcons.Kind.VERIFICATION),
                new NavItem("reporters", "Reporter Management", VectorIcons.Kind.REPORTERS)
        ));
        addGroup("RESCUE OPERATIONS", List.of(
                new NavItem("fleet", "Rescue Fleet", VectorIcons.Kind.FLEET),
                new NavItem("dispatch", "Dispatch Center", VectorIcons.Kind.DISPATCH),
                new NavItem("missions", "Missions", VectorIcons.Kind.MISSIONS),
                new NavItem("mission_history", "Mission History", VectorIcons.Kind.HISTORY)
        ));
        addGroup("RESOURCES", List.of(
                new NavItem("hospitals", "Hospitals", VectorIcons.Kind.HOSPITALS),
                new NavItem("shelters", "Relief Shelters", VectorIcons.Kind.SHELTERS),
                new NavItem("inventory", "Base Inventory", VectorIcons.Kind.INVENTORY)
        ));
        addGroup("SYSTEM", List.of(
                new NavItem("sms", "Offline SMS", VectorIcons.Kind.SMS),
                new NavItem("audit", "Audit Reports", VectorIcons.Kind.AUDIT),
                new NavItem("settings", "Settings", VectorIcons.Kind.SETTINGS)
        ));
    }

    private void addGroup(String title, List<NavItem> items) {
        JLabel header = new JLabel(title);
        header.setFont(FontManager.sectionTag());
        header.setForeground(UIConstants.SIDEBAR_MUTED);
        header.setBorder(new EmptyBorder(12, 10, 6, 8));
        header.setAlignmentX(LEFT_ALIGNMENT);
        groupHeaders.add(header);
        navContainer.add(header);

        for (NavItem item : items) {
            NavButton btn = new NavButton(item);
            buttons.put(item.id(), btn);
            navContainer.add(btn);
            navContainer.add(Box.createVerticalStrut(3));
        }
    }

    public void setActive(String id) {
        this.activeId = id;
        for (Map.Entry<String, NavButton> entry : buttons.entrySet()) {
            entry.getValue().setActive(entry.getKey().equals(id));
        }
        repaint();
    }

    public String getActiveId() {
        return activeId;
    }

    public void toggleCollapsed() {
        setCollapsed(!collapsed);
    }

    public void setCollapsed(boolean collapsed) {
        this.collapsed = collapsed;
        int width = collapsed ? UIConstants.SIDEBAR_COLLAPSED_WIDTH : UIConstants.SIDEBAR_EXPANDED_WIDTH;
        setPreferredSize(new Dimension(width, 0));
        brandLabel.setVisible(!collapsed);
        subBrandLabel.setVisible(!collapsed);
        for (JLabel h : groupHeaders) {
            h.setVisible(!collapsed);
        }
        for (NavButton btn : buttons.values()) {
            btn.setCollapsed(collapsed);
        }
        revalidate();
        repaint();
    }

    public boolean isCollapsed() {
        return collapsed;
    }

    public void applyTheme() {
        setBackground(ThemeManager.getInstance().sidebarBg());
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        g.setColor(ThemeManager.getInstance().sidebarBg());
        g.fillRect(0, 0, getWidth(), getHeight());
    }

    private class NavButton extends JButton {
        private final NavItem item;
        private boolean active;
        private boolean hovered;

        NavButton(NavItem item) {
            this.item = item;
            setText(item.label());
            setIcon(VectorIcons.of(item.icon(), 17, Color.WHITE));
            setHorizontalAlignment(SwingConstants.LEFT);
            setIconTextGap(12);
            setFont(FontManager.bodyBold());
            setForeground(Color.WHITE);
            setFocusPainted(false);
            setBorderPainted(false);
            setContentAreaFilled(false);
            setOpaque(false);
            setBorder(new EmptyBorder(9, 12, 9, 12));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setAlignmentX(LEFT_ALIGNMENT);
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
            setPreferredSize(new Dimension(220, 38));
            setToolTipText(item.label());

            addActionListener(e -> {
                Sidebar.this.setActive(item.id());
                if (onSelect != null) {
                    onSelect.accept(item.id());
                }
            });
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hovered = true; repaint(); }
                @Override public void mouseExited(MouseEvent e) { hovered = false; repaint(); }
            });
        }

        void setActive(boolean active) {
            this.active = active;
            repaint();
        }

        void setCollapsed(boolean collapsed) {
            setText(collapsed ? "" : item.label());
            setHorizontalAlignment(collapsed ? SwingConstants.CENTER : SwingConstants.LEFT);
            setBorder(collapsed ? new EmptyBorder(9, 4, 9, 4) : new EmptyBorder(9, 12, 9, 12));
        }

        @Override
        protected void paintComponent(Graphics g) {
            ThemeManager tm = ThemeManager.getInstance();
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            if (active) {
                g2.setColor(tm.sidebarActive());
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 8, 8);
                g2.setColor(Color.WHITE);
                g2.fillRoundRect(0, 6, 4, getHeight() - 12, 4, 4);
            } else if (hovered) {
                g2.setColor(tm.sidebarHover());
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 8, 8);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }
}
