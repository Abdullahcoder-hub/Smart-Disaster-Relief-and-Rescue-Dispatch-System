package com.sdrs.ui.components;

import javax.swing.Icon;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;

 

 
public final class VectorIcons {
    public enum Kind {
        LOGO, DASHBOARD, ZONES, ALERTS, VERIFICATION, REPORTERS,
        FLEET, DISPATCH, MISSIONS, HISTORY, HOSPITALS, SHELTERS,
        INVENTORY, SMS, AUDIT, SETTINGS,
        BELL, SEARCH, SUN, MOON, MENU, USER, PLUS, REFRESH, CHECK, WARNING,
        EYE, EYE_OFF
    }

    private VectorIcons() {}

    public static Icon of(Kind kind, int size, Color color) {
        return new VectorIcon(kind, size, color);
    }

    private record VectorIcon(Kind kind, int size, Color color) implements Icon {
        @Override
        public int getIconWidth() { return size; }

        @Override
        public int getIconHeight() { return size; }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            g2.translate(x, y);
            g2.setColor(color);
            float s = size;
            float stroke = Math.max(1.4f, s / 11f);
            g2.setStroke(new BasicStroke(stroke, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

            switch (kind) {
                case LOGO -> paintLogo(g2, s);
                case DASHBOARD -> paintDashboard(g2, s);
                case ZONES -> paintPin(g2, s);
                case ALERTS, BELL -> paintBell(g2, s);
                case VERIFICATION, CHECK -> paintShieldCheck(g2, s);
                case REPORTERS, USER -> paintUser(g2, s);
                case FLEET -> paintTruck(g2, s);
                case DISPATCH -> paintSend(g2, s);
                case MISSIONS -> paintTarget(g2, s);
                case HISTORY -> paintClock(g2, s);
                case HOSPITALS -> paintHospital(g2, s);
                case SHELTERS -> paintHome(g2, s);
                case INVENTORY -> paintBox(g2, s);
                case SMS -> paintSms(g2, s);
                case AUDIT -> paintDoc(g2, s);
                case SETTINGS -> paintGear(g2, s);
                case SEARCH -> paintSearch(g2, s);
                case SUN -> paintSun(g2, s);
                case MOON -> paintMoon(g2, s);
                case MENU -> paintMenu(g2, s);
                case PLUS -> paintPlus(g2, s);
                case REFRESH -> paintRefresh(g2, s);
                case WARNING -> paintWarning(g2, s);
                case EYE -> paintEye(g2, s, false);
                case EYE_OFF -> paintEye(g2, s, true);
            }
            g2.dispose();
        }

        private void paintLogo(Graphics2D g2, float s) {
            Path2D shield = new Path2D.Float();
            shield.moveTo(s * 0.50f, s * 0.08f);
            shield.lineTo(s * 0.86f, s * 0.22f);
            shield.lineTo(s * 0.86f, s * 0.52f);
            shield.quadTo(s * 0.86f, s * 0.80f, s * 0.50f, s * 0.93f);
            shield.quadTo(s * 0.14f, s * 0.80f, s * 0.14f, s * 0.52f);
            shield.lineTo(s * 0.14f, s * 0.22f);
            shield.closePath();
            g2.draw(shield);

            Path2D pulse = new Path2D.Float();
            pulse.moveTo(s * 0.25f, s * 0.52f);
            pulse.lineTo(s * 0.39f, s * 0.52f);
            pulse.lineTo(s * 0.46f, s * 0.34f);
            pulse.lineTo(s * 0.55f, s * 0.67f);
            pulse.lineTo(s * 0.62f, s * 0.47f);
            pulse.lineTo(s * 0.75f, s * 0.47f);
            g2.draw(pulse);
        }

        private void paintDashboard(Graphics2D g2, float s) {
            int p = Math.round(s * 0.14f);
            int w = Math.round(s * 0.30f);
            int g = Math.round(s * 0.12f);
            g2.drawRoundRect(p, p, w, w, 3, 3);
            g2.drawRoundRect(p + w + g, p, w, w, 3, 3);
            g2.drawRoundRect(p, p + w + g, w, w, 3, 3);
            g2.drawRoundRect(p + w + g, p + w + g, w, w, 3, 3);
        }

        private void paintPin(Graphics2D g2, float s) {
            g2.drawOval(Math.round(s * 0.25f), Math.round(s * 0.12f), Math.round(s * 0.50f), Math.round(s * 0.50f));
            g2.drawOval(Math.round(s * 0.42f), Math.round(s * 0.29f), Math.round(s * 0.16f), Math.round(s * 0.16f));
            g2.drawLine(Math.round(s * 0.30f), Math.round(s * 0.52f), Math.round(s * 0.50f), Math.round(s * 0.88f));
            g2.drawLine(Math.round(s * 0.70f), Math.round(s * 0.52f), Math.round(s * 0.50f), Math.round(s * 0.88f));
        }

        private void paintBell(Graphics2D g2, float s) {
            Path2D bell = new Path2D.Float();
            bell.moveTo(s * 0.22f, s * 0.68f);
            bell.lineTo(s * 0.27f, s * 0.36f);
            bell.quadTo(s * 0.30f, s * 0.18f, s * 0.50f, s * 0.18f);
            bell.quadTo(s * 0.70f, s * 0.18f, s * 0.73f, s * 0.36f);
            bell.lineTo(s * 0.78f, s * 0.68f);
            bell.closePath();
            g2.draw(bell);
            g2.drawLine(Math.round(s * 0.16f), Math.round(s * 0.68f), Math.round(s * 0.84f), Math.round(s * 0.68f));
            g2.drawLine(Math.round(s * 0.43f), Math.round(s * 0.82f), Math.round(s * 0.57f), Math.round(s * 0.82f));
        }

        private void paintShieldCheck(Graphics2D g2, float s) {
            Path2D shield = new Path2D.Float();
            shield.moveTo(s * 0.50f, s * 0.12f);
            shield.lineTo(s * 0.82f, s * 0.25f);
            shield.lineTo(s * 0.82f, s * 0.52f);
            shield.quadTo(s * 0.82f, s * 0.78f, s * 0.50f, s * 0.89f);
            shield.quadTo(s * 0.18f, s * 0.78f, s * 0.18f, s * 0.52f);
            shield.lineTo(s * 0.18f, s * 0.25f);
            shield.closePath();
            g2.draw(shield);
            Path2D chk = new Path2D.Float();
            chk.moveTo(s * 0.34f, s * 0.52f);
            chk.lineTo(s * 0.46f, s * 0.64f);
            chk.lineTo(s * 0.68f, s * 0.38f);
            g2.draw(chk);
        }

        private void paintUser(Graphics2D g2, float s) {
            g2.drawOval(Math.round(s * 0.34f), Math.round(s * 0.16f), Math.round(s * 0.32f), Math.round(s * 0.32f));
            g2.drawArc(Math.round(s * 0.20f), Math.round(s * 0.54f), Math.round(s * 0.60f), Math.round(s * 0.42f), 0, 180);
        }

        private void paintTruck(Graphics2D g2, float s) {
            g2.drawRect(Math.round(s * 0.12f), Math.round(s * 0.28f), Math.round(s * 0.48f), Math.round(s * 0.38f));
            g2.drawRect(Math.round(s * 0.60f), Math.round(s * 0.40f), Math.round(s * 0.26f), Math.round(s * 0.26f));
            g2.drawOval(Math.round(s * 0.20f), Math.round(s * 0.68f), Math.round(s * 0.16f), Math.round(s * 0.16f));
            g2.drawOval(Math.round(s * 0.64f), Math.round(s * 0.68f), Math.round(s * 0.16f), Math.round(s * 0.16f));
        }

        private void paintSend(Graphics2D g2, float s) {
            Path2D p = new Path2D.Float();
            p.moveTo(s * 0.15f, s * 0.50f);
            p.lineTo(s * 0.85f, s * 0.18f);
            p.lineTo(s * 0.55f, s * 0.84f);
            p.lineTo(s * 0.44f, s * 0.56f);
            p.closePath();
            g2.draw(p);
        }

        private void paintTarget(Graphics2D g2, float s) {
            g2.drawOval(Math.round(s * 0.14f), Math.round(s * 0.14f), Math.round(s * 0.72f), Math.round(s * 0.72f));
            g2.drawOval(Math.round(s * 0.32f), Math.round(s * 0.32f), Math.round(s * 0.36f), Math.round(s * 0.36f));
            g2.fillOval(Math.round(s * 0.44f), Math.round(s * 0.44f), Math.round(s * 0.12f), Math.round(s * 0.12f));
        }

        private void paintClock(Graphics2D g2, float s) {
            g2.drawOval(Math.round(s * 0.15f), Math.round(s * 0.15f), Math.round(s * 0.70f), Math.round(s * 0.70f));
            g2.drawLine(Math.round(s * 0.50f), Math.round(s * 0.30f), Math.round(s * 0.50f), Math.round(s * 0.52f));
            g2.drawLine(Math.round(s * 0.50f), Math.round(s * 0.52f), Math.round(s * 0.66f), Math.round(s * 0.60f));
        }

        private void paintHospital(Graphics2D g2, float s) {
            g2.drawRoundRect(Math.round(s * 0.18f), Math.round(s * 0.18f), Math.round(s * 0.64f), Math.round(s * 0.64f), 4, 4);
            g2.drawLine(Math.round(s * 0.50f), Math.round(s * 0.32f), Math.round(s * 0.50f), Math.round(s * 0.68f));
            g2.drawLine(Math.round(s * 0.32f), Math.round(s * 0.50f), Math.round(s * 0.68f), Math.round(s * 0.50f));
        }

        private void paintHome(Graphics2D g2, float s) {
            Path2D p = new Path2D.Float();
            p.moveTo(s * 0.15f, s * 0.48f);
            p.lineTo(s * 0.50f, s * 0.16f);
            p.lineTo(s * 0.85f, s * 0.48f);
            g2.draw(p);
            g2.drawRect(Math.round(s * 0.25f), Math.round(s * 0.44f), Math.round(s * 0.50f), Math.round(s * 0.38f));
        }

        private void paintBox(Graphics2D g2, float s) {
            g2.drawRoundRect(Math.round(s * 0.16f), Math.round(s * 0.22f), Math.round(s * 0.68f), Math.round(s * 0.60f), 4, 4);
            g2.drawLine(Math.round(s * 0.16f), Math.round(s * 0.40f), Math.round(s * 0.84f), Math.round(s * 0.40f));
            g2.drawLine(Math.round(s * 0.40f), Math.round(s * 0.54f), Math.round(s * 0.60f), Math.round(s * 0.54f));
        }

        private void paintSms(Graphics2D g2, float s) {
            g2.drawRoundRect(Math.round(s * 0.14f), Math.round(s * 0.20f), Math.round(s * 0.72f), Math.round(s * 0.50f), 6, 6);
            g2.drawLine(Math.round(s * 0.26f), Math.round(s * 0.70f), Math.round(s * 0.22f), Math.round(s * 0.84f));
            g2.drawLine(Math.round(s * 0.22f), Math.round(s * 0.84f), Math.round(s * 0.42f), Math.round(s * 0.70f));
        }

        private void paintDoc(Graphics2D g2, float s) {
            g2.drawRoundRect(Math.round(s * 0.22f), Math.round(s * 0.14f), Math.round(s * 0.56f), Math.round(s * 0.72f), 4, 4);
            g2.drawLine(Math.round(s * 0.34f), Math.round(s * 0.36f), Math.round(s * 0.66f), Math.round(s * 0.36f));
            g2.drawLine(Math.round(s * 0.34f), Math.round(s * 0.52f), Math.round(s * 0.66f), Math.round(s * 0.52f));
            g2.drawLine(Math.round(s * 0.34f), Math.round(s * 0.68f), Math.round(s * 0.54f), Math.round(s * 0.68f));
        }

        private void paintGear(Graphics2D g2, float s) {
            g2.drawOval(Math.round(s * 0.34f), Math.round(s * 0.34f), Math.round(s * 0.32f), Math.round(s * 0.32f));
            g2.drawOval(Math.round(s * 0.18f), Math.round(s * 0.18f), Math.round(s * 0.64f), Math.round(s * 0.64f));
        }

        private void paintSearch(Graphics2D g2, float s) {
            g2.drawOval(Math.round(s * 0.16f), Math.round(s * 0.16f), Math.round(s * 0.50f), Math.round(s * 0.50f));
            g2.drawLine(Math.round(s * 0.60f), Math.round(s * 0.60f), Math.round(s * 0.84f), Math.round(s * 0.84f));
        }

        private void paintSun(Graphics2D g2, float s) {
            g2.drawOval(Math.round(s * 0.30f), Math.round(s * 0.30f), Math.round(s * 0.40f), Math.round(s * 0.40f));
            g2.drawLine(Math.round(s * 0.50f), Math.round(s * 0.10f), Math.round(s * 0.50f), Math.round(s * 0.20f));
            g2.drawLine(Math.round(s * 0.50f), Math.round(s * 0.80f), Math.round(s * 0.50f), Math.round(s * 0.90f));
            g2.drawLine(Math.round(s * 0.10f), Math.round(s * 0.50f), Math.round(s * 0.20f), Math.round(s * 0.50f));
            g2.drawLine(Math.round(s * 0.80f), Math.round(s * 0.50f), Math.round(s * 0.90f), Math.round(s * 0.50f));
        }

        private void paintMoon(Graphics2D g2, float s) {
            g2.drawArc(Math.round(s * 0.20f), Math.round(s * 0.18f), Math.round(s * 0.60f), Math.round(s * 0.64f), 60, 230);
        }

        private void paintMenu(Graphics2D g2, float s) {
            g2.drawLine(Math.round(s * 0.18f), Math.round(s * 0.28f), Math.round(s * 0.82f), Math.round(s * 0.28f));
            g2.drawLine(Math.round(s * 0.18f), Math.round(s * 0.50f), Math.round(s * 0.82f), Math.round(s * 0.50f));
            g2.drawLine(Math.round(s * 0.18f), Math.round(s * 0.72f), Math.round(s * 0.82f), Math.round(s * 0.72f));
        }

        private void paintPlus(Graphics2D g2, float s) {
            g2.drawLine(Math.round(s * 0.50f), Math.round(s * 0.20f), Math.round(s * 0.50f), Math.round(s * 0.80f));
            g2.drawLine(Math.round(s * 0.20f), Math.round(s * 0.50f), Math.round(s * 0.80f), Math.round(s * 0.50f));
        }

        private void paintRefresh(Graphics2D g2, float s) {
            g2.drawArc(Math.round(s * 0.18f), Math.round(s * 0.18f), Math.round(s * 0.64f), Math.round(s * 0.64f), 30, 290);
        }

        private void paintWarning(Graphics2D g2, float s) {
            Path2D tri = new Path2D.Float();
            tri.moveTo(s * 0.50f, s * 0.14f);
            tri.lineTo(s * 0.86f, s * 0.82f);
            tri.lineTo(s * 0.14f, s * 0.82f);
            tri.closePath();
            g2.draw(tri);
            g2.drawLine(Math.round(s * 0.50f), Math.round(s * 0.38f), Math.round(s * 0.50f), Math.round(s * 0.58f));
            g2.fillOval(Math.round(s * 0.46f), Math.round(s * 0.66f), Math.round(s * 0.08f), Math.round(s * 0.08f));
        }

        private void paintEye(Graphics2D g2, float s, boolean crossed) {
            g2.drawOval(Math.round(s * 0.16f), Math.round(s * 0.28f),
                    Math.round(s * 0.68f), Math.round(s * 0.44f));
            g2.drawOval(Math.round(s * 0.42f), Math.round(s * 0.42f),
                    Math.round(s * 0.16f), Math.round(s * 0.16f));
            if (crossed) {
                g2.drawLine(Math.round(s * 0.18f), Math.round(s * 0.82f),
                        Math.round(s * 0.82f), Math.round(s * 0.18f));
            }
        }
    }
}
