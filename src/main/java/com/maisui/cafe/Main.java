package com.maisui.cafe;

import com.formdev.flatlaf.FlatLightLaf;
import com.maisui.cafe.db.Database;
import com.maisui.cafe.ui.MainFrame;
import com.maisui.cafe.ui.Ui;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.awt.EventQueue;

/**
 * 程序入口：初始化外观、数据库，再打开主窗口。
 */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        System.setProperty("sun.java2d.uiScale.enabled", "true");
        EventQueue.invokeLater(() -> {
            try {
                FlatLightLaf.setup();
                Ui.installDefaults();
                Database.getInstance().init();
            } catch (Exception e) {
                e.printStackTrace();
                JOptionPane.showMessageDialog(null,
                        "启动失败：" + e.getMessage() + "\n请确认 data 目录可写。",
                        "麦穗咖啡", JOptionPane.ERROR_MESSAGE);
                return;
            }
            SwingUtilities.invokeLater(() -> new MainFrame().setVisible(true));
        });
    }
}
