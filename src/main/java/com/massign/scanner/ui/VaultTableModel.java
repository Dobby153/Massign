package com.massign.scanner.ui;

import com.massign.scanner.vault.VaultEntry;
import com.massign.scanner.vault.VaultManager;

import javax.swing.table.AbstractTableModel;
import java.util.ArrayList;
import java.util.List;

public class VaultTableModel extends AbstractTableModel {

    private static final String[] COLUMNS = {"On", "Parameter", "Value", "Path", "Source"};

    private final VaultManager vaultManager;
    private List<VaultEntry> rows = new ArrayList<>();

    public VaultTableModel(VaultManager vaultManager) {
        this.vaultManager = vaultManager;
        this.rows = vaultManager.entries();
        vaultManager.addListener(entries -> {
            rows = entries;
            javax.swing.SwingUtilities.invokeLater(this::fireTableDataChanged);
        });
    }

    public VaultEntry entryAt(int row) {
        return rows.get(row);
    }

    @Override
    public int getRowCount() {
        return rows.size();
    }

    @Override
    public int getColumnCount() {
        return COLUMNS.length;
    }

    @Override
    public String getColumnName(int column) {
        return COLUMNS[column];
    }

    @Override
    public Class<?> getColumnClass(int columnIndex) {
        return columnIndex == 0 ? Boolean.class : String.class;
    }

    @Override
    public boolean isCellEditable(int rowIndex, int columnIndex) {
        return columnIndex == 0;
    }

    @Override
    public Object getValueAt(int rowIndex, int columnIndex) {
        VaultEntry entry = rows.get(rowIndex);
        return switch (columnIndex) {
            case 0 -> entry.enabled();
            case 1 -> entry.parameterName();
            case 2 -> entry.value();
            case 3 -> entry.path().orElse("");
            case 4 -> entry.source().toString();
            default -> "";
        };
    }

    @Override
    public void setValueAt(Object value, int rowIndex, int columnIndex) {
        if (columnIndex == 0) {
            VaultEntry entry = rows.get(rowIndex);
            vaultManager.update(entry.withEnabled((Boolean) value));
        }
    }
}
