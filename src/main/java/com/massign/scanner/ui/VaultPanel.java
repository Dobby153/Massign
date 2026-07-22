package com.massign.scanner.ui;

import burp.api.montoya.MontoyaApi;
import com.massign.scanner.vault.PathSyntax;
import com.massign.scanner.vault.VaultEntry;
import com.massign.scanner.vault.VaultJsonSchema;
import com.massign.scanner.vault.VaultManager;
import com.massign.scanner.vault.VaultSource;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class VaultPanel extends JPanel {

    private final MontoyaApi api;
    private final VaultManager vaultManager;
    private final JTable table;

    public VaultPanel(MontoyaApi api, VaultManager vaultManager) {
        this.api = api;
        this.vaultManager = vaultManager;
        setLayout(new BorderLayout(4, 4));
        setBorder(BorderFactory.createTitledBorder("Vault"));

        VaultTableModel model = new VaultTableModel(vaultManager);
        table = new JTable(model);
        table.getColumnModel().getColumn(0).setMaxWidth(32);
        table.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() == 2) {
                    onEditSelected();
                }
            }
        });
        add(new JScrollPane(table), BorderLayout.CENTER);

        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton fetchButton = new JButton("Fetch from Proxy...");
        JButton importButton = new JButton("Import JSON...");
        JButton exportButton = new JButton("Export JSON...");
        JButton addButton = new JButton("Add Manually...");
        JButton editButton = new JButton("Edit Selected...");
        JButton deleteButton = new JButton("Delete Selected");

        fetchButton.addActionListener(e -> ProxyHistoryFilterDialog.showAndFetch(this, api, vaultManager));
        importButton.addActionListener(e -> onImportJson());
        exportButton.addActionListener(e -> onExportJson());
        addButton.addActionListener(e -> onAddManually());
        editButton.addActionListener(e -> onEditSelected());
        deleteButton.addActionListener(e -> onDeleteSelected());

        toolbar.add(fetchButton);
        toolbar.add(importButton);
        toolbar.add(exportButton);
        toolbar.add(addButton);
        toolbar.add(editButton);
        toolbar.add(deleteButton);
        add(toolbar, BorderLayout.NORTH);
    }

    private void onImportJson() {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileFilter(new FileNameExtensionFilter("JSON wordlist (*.json)", "json"));
        int result = chooser.showOpenDialog(this);
        if (result != JFileChooser.APPROVE_OPTION) {
            return;
        }
        Path path = chooser.getSelectedFile().toPath();
        try {
            String content = Files.readString(path);
            VaultJsonSchema.ImportResult imported = VaultJsonSchema.parse(content);
            vaultManager.addAll(imported.entries());
            if (!imported.warnings().isEmpty()) {
                JOptionPane.showMessageDialog(this,
                        String.join("\n", imported.warnings()),
                        "Import warnings (" + imported.entries().size() + " entries imported)",
                        JOptionPane.WARNING_MESSAGE);
            }
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, "Could not read file: " + e.getMessage(),
                    "Import failed", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void onExportJson() {
        List<VaultEntry> entries = vaultManager.entries();
        if (entries.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Vault is empty -- nothing to export.",
                    "Nothing to export", JOptionPane.WARNING_MESSAGE);
            return;
        }

        JFileChooser chooser = new JFileChooser();
        chooser.setFileFilter(new FileNameExtensionFilter("JSON wordlist (*.json)", "json"));
        chooser.setSelectedFile(new java.io.File("vault-export.json"));
        int result = chooser.showSaveDialog(this);
        if (result != JFileChooser.APPROVE_OPTION) {
            return;
        }

        Path path = chooser.getSelectedFile().toPath();
        if (!path.getFileName().toString().toLowerCase().endsWith(".json")) {
            path = path.resolveSibling(path.getFileName() + ".json");
        }
        if (Files.exists(path)) {
            int overwrite = JOptionPane.showConfirmDialog(this,
                    path.getFileName() + " already exists. Overwrite it?",
                    "Confirm overwrite", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (overwrite != JOptionPane.YES_OPTION) {
                return;
            }
        }

        try {
            Files.writeString(path, VaultJsonSchema.write(entries));
            JOptionPane.showMessageDialog(this,
                    "Exported " + entries.size() + " entries to " + path.getFileName() + ".",
                    "Export complete", JOptionPane.INFORMATION_MESSAGE);
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, "Could not write file: " + e.getMessage(),
                    "Export failed", JOptionPane.ERROR_MESSAGE);
        }
    }

    private record EditedFields(String parameter, String value, String path) {
    }

    private Optional<EditedFields> showEntryDialog(String title, String initialParameter, String initialValue, String initialPath) {
        JTextField paramField = new JTextField(initialParameter);
        JTextField valueField = new JTextField(initialValue);
        JTextField pathField = new JTextField(initialPath);

        JPanel form = new JPanel(new GridLayout(0, 1, 2, 2));
        form.add(new JLabel("Parameter name:"));
        form.add(paramField);
        form.add(new JLabel("Value:"));
        form.add(valueField);
        form.add(new JLabel("Path (optional, dotted, e.g. user.profile.role):"));
        form.add(pathField);

        int result = JOptionPane.showConfirmDialog(this, form, title,
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (result != JOptionPane.OK_OPTION) {
            return Optional.empty();
        }
        String parameter = paramField.getText().trim();
        if (parameter.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Parameter name is required.", "Invalid entry", JOptionPane.ERROR_MESSAGE);
            return Optional.empty();
        }
        return Optional.of(new EditedFields(parameter, valueField.getText(), pathField.getText().trim()));
    }

    private void onAddManually() {
        showEntryDialog("Add Vault Entry", "", "", "").ifPresent(fields -> {
            PathSyntax syntax = fields.path().isEmpty() ? PathSyntax.NONE : PathSyntax.JSON_DOTTED;
            vaultManager.add(VaultEntry.of(fields.parameter(), fields.value(),
                    fields.path().isEmpty() ? null : fields.path(), syntax, VaultSource.MANUAL_UI));
        });
    }

    private void onEditSelected() {
        int[] selectedRows = table.getSelectedRows();
        if (selectedRows.length == 0) {
            JOptionPane.showMessageDialog(this, "Select one vault entry to edit first.", "Nothing selected", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (selectedRows.length > 1) {
            JOptionPane.showMessageDialog(this, "Select exactly one vault entry to edit.", "Multiple entries selected", JOptionPane.WARNING_MESSAGE);
            return;
        }
        VaultTableModel model = (VaultTableModel) table.getModel();
        VaultEntry original = model.entryAt(selectedRows[0]);

        showEntryDialog("Edit Vault Entry", original.parameterName(), original.value(), original.path().orElse(""))
                .ifPresent(fields -> {
                    PathSyntax syntax = fields.path().isEmpty() ? PathSyntax.NONE : PathSyntax.JSON_DOTTED;
                    VaultEntry updated = new VaultEntry(original.id(), fields.parameter(), fields.value(),
                            fields.path().isEmpty() ? Optional.empty() : Optional.of(fields.path()),
                            syntax, original.source(), original.enabled());
                    vaultManager.update(updated);
                });
    }

    private void onDeleteSelected() {
        VaultTableModel model = (VaultTableModel) table.getModel();
        int[] selectedRows = table.getSelectedRows();
        List<VaultEntry> toDelete = new ArrayList<>();
        for (int row : selectedRows) {
            toDelete.add(model.entryAt(row));
        }
        for (VaultEntry entry : toDelete) {
            vaultManager.remove(entry.id());
        }
    }
}
