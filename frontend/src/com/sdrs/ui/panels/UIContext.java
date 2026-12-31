package com.sdrs.ui.panels;

import com.sdrs.SDRSApplication;
import com.sdrs.alerts.AlertSource;

import javax.swing.JFrame;
import java.util.List;

 

 
public interface UIContext {
    record ActivityEntry(String activity, String module, String timestamp, String status) {}

    @FunctionalInterface
    interface ThrowingTask {
        void run() throws Exception;
    }

    SDRSApplication getApp();
    JFrame getFrame();
    void runSync(String actionName, String module, ThrowingTask task);
    void runAsync(String actionName, String module, ThrowingTask backgroundTask, Runnable onEdtSuccess);
    void logActivity(String activity, String module, String status);
    List<ActivityEntry> getActivities();
    void clearActivities();
    void notifyIncidentReport(AlertSource alert);
    void refreshAll();
    void navigateTo(String viewId);
    String getGlobalSearch();
    void showMessage(String title, String message);
    void showError(String title, Throwable error);
    void applyThemeToAll();
}
