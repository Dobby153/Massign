package com.massign.scanner.ui;

import com.massign.scanner.scan.ScanResult;

import javax.swing.SwingUtilities;
import javax.swing.table.AbstractTableModel;
import java.util.ArrayList;
import java.util.List;

public class ResultsTableModel extends AbstractTableModel {

    private static final String[] COLUMNS = {"Parameter", "Value", "Location", "Verdict", "Note"};

    private final List<ScanResult> rows = new ArrayList<>();

    public void clear() {
        rows.clear();
        fireTableDataChanged();
    }

    public void addResult(ScanResult result) {
        if (SwingUtilities.isEventDispatchThread()) {
            addResultOnEdt(result);
        } else {
            SwingUtilities.invokeLater(() -> addResultOnEdt(result));
        }
    }

    private void addResultOnEdt(ScanResult result) {
        rows.add(result);
        int row = rows.size() - 1;
        fireTableRowsInserted(row, row);
    }

    public ScanResult resultAt(int row) {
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
    public Object getValueAt(int rowIndex, int columnIndex) {
        ScanResult result = rows.get(rowIndex);
        return switch (columnIndex) {
            case 0 -> result.entry().parameterName();
            case 1 -> result.entry().value();
            case 2 -> result.location();
            case 3 -> result.diff().verdict().toString();
            case 4 -> result.diff().note();
            default -> "";
        };
    }
}
