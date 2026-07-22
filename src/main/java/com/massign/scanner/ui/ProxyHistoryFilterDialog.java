package com.massign.scanner.ui;

import burp.api.montoya.MontoyaApi;
import burp.api.montoya.http.message.ContentType;
import com.massign.scanner.vault.ProxyHistoryVaultImporter;
import com.massign.scanner.vault.VaultEntry;
import com.massign.scanner.vault.VaultManager;

import javax.swing.*;
import java.awt.*;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class ProxyHistoryFilterDialog {

    private static final String[] METHODS = {"GET", "POST", "PUT", "PATCH", "DELETE"};
    private static final ContentType[] CONTENT_TYPES = {
            ContentType.JSON, ContentType.URL_ENCODED, ContentType.XML, ContentType.MULTIPART
    };

    private ProxyHistoryFilterDialog() {
    }

    public static void showAndFetch(Component parent, MontoyaApi api, VaultManager vaultManager) {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));

        panel.add(new JLabel("Always limited to in-scope requests. Leave all boxes in a group unchecked to match any."));

        JPanel methodsRow = new JPanel(new FlowLayout(FlowLayout.LEFT));
        methodsRow.add(new JLabel("Methods:"));
        JCheckBox[] methodBoxes = new JCheckBox[METHODS.length];
        for (int i = 0; i < METHODS.length; i++) {
            methodBoxes[i] = new JCheckBox(METHODS[i]);
            methodsRow.add(methodBoxes[i]);
        }
        panel.add(methodsRow);

        JPanel contentTypesRow = new JPanel(new FlowLayout(FlowLayout.LEFT));
        contentTypesRow.add(new JLabel("Content-Types:"));
        JCheckBox[] contentTypeBoxes = new JCheckBox[CONTENT_TYPES.length];
        for (int i = 0; i < CONTENT_TYPES.length; i++) {
            contentTypeBoxes[i] = new JCheckBox(CONTENT_TYPES[i].toString());
            contentTypesRow.add(contentTypeBoxes[i]);
        }
        panel.add(contentTypesRow);

        int result = JOptionPane.showConfirmDialog(parent, panel, "Fetch Vault Entries from Proxy History",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (result != JOptionPane.OK_OPTION) {
            return;
        }

        Set<String> selectedMethods = indicesOf(methodBoxes, METHODS);
        Set<ContentType> selectedContentTypes = indicesOf(contentTypeBoxes, CONTENT_TYPES);

        ProxyHistoryVaultImporter.Filters filters = new ProxyHistoryVaultImporter.Filters(selectedMethods, selectedContentTypes);
        List<VaultEntry> harvested = ProxyHistoryVaultImporter.harvest(api, filters);
        vaultManager.addAll(harvested);

        JOptionPane.showMessageDialog(parent, "Harvested " + harvested.size() + " parameter/value pair(s) from proxy history.",
                "Fetch complete", JOptionPane.INFORMATION_MESSAGE);
    }

    private static <T> Set<T> indicesOf(JCheckBox[] boxes, T[] values) {
        Set<T> selected = new HashSet<>();
        for (int i = 0; i < boxes.length; i++) {
            if (boxes[i].isSelected()) {
                selected.add(values[i]);
            }
        }
        return selected;
    }
}
