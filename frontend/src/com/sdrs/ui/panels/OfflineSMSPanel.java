package com.sdrs.ui.panels;

import com.sdrs.alerts.OfflineSMSAlert;
import com.sdrs.engine.OfflineAlertBuffer;
import com.sdrs.model.DisasterZone;
import com.sdrs.ui.components.ModernButton;
import com.sdrs.ui.components.ModernTable;
import com.sdrs.ui.components.RoundedPanel;
import com.sdrs.ui.components.StatCard;
import com.sdrs.ui.components.StatusBadge;
import com.sdrs.ui.components.VectorIcons;
import com.sdrs.ui.theme.FontManager;
import com.sdrs.ui.theme.ThemeManager;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

 


 
public class OfflineSMSPanel extends JPanel implements RefreshablePanel {
    private final UIContext ctx;
    private final JLabel titleLabel = new JLabel("Offline SMS Gateway");
    private final JLabel subtitleLabel = new JLabel("Store-and-forward emergency SMS packet buffer with deduplication");

    private final StatCard pendingCard;
    private final StatCard processedCard;
    private final StatCard networkCard;
    private final StatCard dedupCard;

    private final ModernTable table;
    private final RoundedPanel tableCard = new RoundedPanel(new BorderLayout(0, 10));
    private final JLabel tableTitle = new JLabel("Queued Offline SMS Packets");

    public OfflineSMSPanel(UIContext ctx) {
        this.ctx = ctx;
        setLayout(new BorderLayout(0, 14));
        setBorder(new EmptyBorder(18, 20, 20, 20));
        setOpaque(false);

        ModernButton receiveBtn = new ModernButton("Receive SMS Packet", ModernButton.Variant.PRIMARY);
        receiveBtn.addActionListener(e -> receiveSmsDialog());

        ModernButton batchBtn = new ModernButton("Process Batch", ModernButton.Variant.SUCCESS);
        batchBtn.addActionListener(e -> processBatchDialog());

        ModernButton toggleNetBtn = new ModernButton("Toggle Network Sync", ModernButton.Variant.OUTLINE);
        toggleNetBtn.addActionListener(e -> toggleNetwork());

        JPanel header = PanelSupport.createPageHeader(titleLabel, subtitleLabel, receiveBtn, batchBtn, toggleNetBtn);

        ThemeManager tm = ThemeManager.getInstance();
        pendingCard = new StatCard("Pending SMS Packets", VectorIcons.Kind.SMS, tm.warning(), "QUEUED", StatusBadge.Tone.WARNING);
        processedCard = new StatCard("Processed Packets", VectorIcons.Kind.CHECK, tm.success(), "SYNCED", StatusBadge.Tone.SUCCESS);
        networkCard = new StatCard("Gateway Network", VectorIcons.Kind.REFRESH, tm.secondary(), "OFFLINE", StatusBadge.Tone.DANGER);
        dedupCard = new StatCard("Tracked Deduplication Keys", VectorIcons.Kind.VERIFICATION, tm.teal(), "ACTIVE", StatusBadge.Tone.INFO);

        JPanel statsRow = new JPanel(new GridLayout(1, 4, 14, 14));
        statsRow.setOpaque(false);
        statsRow.setPreferredSize(new Dimension(0, 132));
        statsRow.add(pendingCard);
        statsRow.add(processedCard);
        statsRow.add(networkCard);
        statsRow.add(dedupCard);

        table = new ModernTable("Alert ID", "Zone", "Disaster", "Trapped", "Injured",
                "Critical", "Details", "Sender Phone", "Timestamp", "Raw Packet");

        tableCard.setBorder(new EmptyBorder(14, 16, 14, 16));
        tableTitle.setFont(FontManager.h3());
        tableCard.add(tableTitle, BorderLayout.NORTH);
        tableCard.add(table, BorderLayout.CENTER);

        JPanel topStack = new JPanel(new BorderLayout(0, 14));
        topStack.setOpaque(false);
        topStack.add(header, BorderLayout.NORTH);
        topStack.add(statsRow, BorderLayout.CENTER);

        add(topStack, BorderLayout.NORTH);
        add(tableCard, BorderLayout.CENTER);
        applyTheme();
    }

    @Override
    public void refreshData() {
        OfflineAlertBuffer buf = ctx.getApp().getSmsBuffer();
        int pending = buf.getPendingCount();
        int processed = buf.getProcessedCount();
        boolean online = buf.isNetworkOnline();
        int seen = buf.getSeenPacketKeys().size();

        pendingCard.update(String.valueOf(pending), "awaiting verification",
                pending > 0 ? "QUEUED" : "EMPTY", pending > 0 ? StatusBadge.Tone.WARNING : StatusBadge.Tone.SUCCESS);
        processedCard.update(String.valueOf(processed), "verified & forwarded", "PROCESSED", StatusBadge.Tone.SUCCESS);
        networkCard.update(online ? "ONLINE" : "OFFLINE",
                online ? "Auto-sync enabled" : "Buffering locally",
                online ? "ONLINE" : "OFFLINE",
                online ? StatusBadge.Tone.SUCCESS : StatusBadge.Tone.DANGER);
        dedupCard.update(String.valueOf(seen), "duplicate packets blocked", "PERSISTED", StatusBadge.Tone.INFO);

        var model = table.getModel();
        model.setRowCount(0);
        for (OfflineSMSAlert a : buf.getPendingPackets()) {
            model.addRow(new Object[]{
                    a.getAlertId(), a.getZoneId(), a.getDisasterType().name(),
                    a.getTrappedCount(), a.getInjuredCount(), a.getCriticalCount(),
                    a.getDetails(),
                    com.sdrs.util.ValidationUtils.maskPhone(a.getSenderPhone()),
                    a.getTimestamp(), a.getRawPacket()
            });
        }
    }

    private void receiveSmsDialog() {
        List<DisasterZone> zones = ctx.getApp().getZones();
        if (zones.isEmpty()) {
            ctx.showMessage("No Incident Zones", "Submit an incident through the public portal before buffering a zone-specific SMS.");
            return;
        }
        DisasterZone sampleZone = zones.get(0);
        JTextField smsField = new JTextField("SOS#" + sampleZone.getZoneId() + "#"
                + sampleZone.getDisasterType().name() + "#TRAPPED:10#INJURED:2#USER:03001234567");
        smsField.setToolTipText("Legacy packets remain supported; public reports can include critical injuries and details.");
        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        PanelSupport.addGridRow(form, 0, "Raw SMS Payload:", smsField);

        if (!PanelSupport.showFormDialog(ctx.getFrame(), "Receive Offline SMS Packet", form)) return;

        ctx.runSync("Receive Offline SMS", "Offline SMS", () -> {
            OfflineSMSAlert alert = ctx.getApp().getSmsBuffer().receiveRawSMS(
                    smsField.getText(),
                    ctx.getApp().getZones().stream().collect(Collectors.toMap(DisasterZone::getZoneId, z -> z)));
            ctx.notifyIncidentReport(alert);
            ctx.showMessage("SMS Buffered", "Queued offline packet: " + alert.toReportEntry());
        });
    }

    private void processBatchDialog() {
        JSpinner sizeSpin = new JSpinner(new SpinnerNumberModel(10, 1, 100, 1));
        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        PanelSupport.addGridRow(form, 0, "Batch Size:", sizeSpin);

        if (!PanelSupport.showFormDialog(ctx.getFrame(), "Process SMS Batch", form)) return;
        int size = (Integer) sizeSpin.getValue();
        final int[] countHolder = new int[1];
        List<OfflineSMSAlert> processedAlerts = new ArrayList<>();
        ctx.runAsync("Process SMS Batch (" + size + ")", "Offline SMS", () -> {
            List<OfflineSMSAlert> done = ctx.getApp().getSmsBuffer()
                    .processBatch(size, ctx.getApp().getVerificationEngine());
            processedAlerts.addAll(done);
            ctx.getApp().getDispatchCenter().refreshPriorityQueue();
            if (!done.isEmpty()) {
                ctx.getApp().saveData();
            }
            countHolder[0] = done.size();
        }, () -> {
            processedAlerts.forEach(ctx::notifyIncidentReport);
            ctx.refreshAll();
            ctx.showMessage("Batch Processed", "Processed " + countHolder[0] + " queued SMS packet(s).");
        });
    }

    private void toggleNetwork() {
        OfflineAlertBuffer buf = ctx.getApp().getSmsBuffer();
        boolean nextOnline = !buf.isNetworkOnline();
        final int[] syncedCount = new int[1];
        List<OfflineSMSAlert> synchronizedAlerts = new ArrayList<>();
        ctx.runAsync("Toggle SMS Network -> " + (nextOnline ? "ONLINE" : "OFFLINE"), "Offline SMS", () -> {
            buf.setNetworkOnline(nextOnline);
            if (nextOnline) {
                synchronizedAlerts.addAll(buf.synchronizeWhenOnline(ctx.getApp().getVerificationEngine()));
                syncedCount[0] = synchronizedAlerts.size();
                ctx.getApp().getDispatchCenter().refreshPriorityQueue();
            }
            ctx.getApp().saveData();
        }, () -> {
            synchronizedAlerts.forEach(ctx::notifyIncidentReport);
            ctx.refreshAll();
            ctx.showMessage("Gateway Status", nextOnline
                    ? "Network is ONLINE. Synchronized " + syncedCount[0] + " packet(s)."
                    : "Network is now OFFLINE. Incoming SMS packets will be buffered.");
        });
    }

    @Override
    public void applyTheme() {
        ThemeManager tm = ThemeManager.getInstance();
        setBackground(tm.bg());
        titleLabel.setForeground(tm.text());
        subtitleLabel.setForeground(tm.mutedText());
        tableTitle.setForeground(tm.text());
        pendingCard.applyTheme();
        processedCard.applyTheme();
        networkCard.applyTheme();
        dedupCard.applyTheme();
        table.applyTheme();
        tableCard.repaint();
        repaint();
    }
}
