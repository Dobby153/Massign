package com.massign.scanner.ui;

import burp.api.montoya.MontoyaApi;
import com.massign.scanner.scan.ScanResult;

import javax.swing.*;
import javax.swing.table.TableRowSorter;
import java.awt.*;

public class ResultsPanel extends JPanel {

    private final ResultsTableModel model = new ResultsTableModel();
    private final JTable table = new JTable(model);
    private final JTextArea evidenceArea = new JTextArea(2, 0);
    private final RequestResponseDetailPanel detailPanel;
    private final JProgressBar progressBar = new JProgressBar(0, 100);
    private final JLabel statusLabel = new JLabel("Idle");

    public ResultsPanel(MontoyaApi api) {
        detailPanel = new RequestResponseDetailPanel(api);

        setLayout(new BorderLayout(4, 4));
        setBorder(BorderFactory.createTitledBorder("Results"));

        TableRowSorter<ResultsTableModel> sorter = new TableRowSorter<>(model);
        table.setRowSorter(sorter);
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                onSelectionChanged();
            }
        });

        JTextField filterField = new JTextField();
        filterField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) { applyFilter(sorter, filterField.getText()); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { applyFilter(sorter, filterField.getText()); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { applyFilter(sorter, filterField.getText()); }
        });
        JPanel filterPanel = new JPanel(new BorderLayout(4, 4));
        filterPanel.add(new JLabel("Filter:"), BorderLayout.WEST);
        filterPanel.add(filterField, BorderLayout.CENTER);

        evidenceArea.setEditable(false);
        evidenceArea.setLineWrap(true);
        evidenceArea.setWrapStyleWord(true);
        evidenceArea.setBackground(table.getBackground());
        evidenceArea.setBorder(BorderFactory.createEmptyBorder(2, 4, 2, 4));

        JPanel detailContainer = new JPanel(new BorderLayout());
        detailContainer.add(evidenceArea, BorderLayout.NORTH);
        detailContainer.add(detailPanel, BorderLayout.CENTER);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT,
                new JScrollPane(table), detailContainer);
        split.setResizeWeight(0.4);

        JPanel statusPanel = new JPanel(new BorderLayout(4, 4));
        progressBar.setStringPainted(true);
        statusPanel.add(statusLabel, BorderLayout.WEST);
        statusPanel.add(progressBar, BorderLayout.CENTER);

        add(filterPanel, BorderLayout.NORTH);
        add(split, BorderLayout.CENTER);
        add(statusPanel, BorderLayout.SOUTH);
    }

    private void applyFilter(TableRowSorter<ResultsTableModel> sorter, String text) {
        if (text == null || text.isBlank()) {
            sorter.setRowFilter(null);
        } else {
            sorter.setRowFilter(javax.swing.RowFilter.regexFilter("(?i)" + java.util.regex.Pattern.quote(text)));
        }
    }

    private void onSelectionChanged() {
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) {
            evidenceArea.setText("");
            detailPanel.clear();
            return;
        }
        int modelRow = table.convertRowIndexToModel(viewRow);
        ScanResult result = model.resultAt(modelRow);

        StringBuilder sb = new StringBuilder();
        sb.append(result.diff().verdict()).append(" — ");
        sb.append(result.entry().parameterName()).append(" = ").append(result.entry().value());
        sb.append(" (").append(result.location()).append(")");
        result.diff().matchedPath().ifPresent(p -> sb.append(" — matched at ").append(p));
        sb.append("\n").append(result.diff().note());
        evidenceArea.setText(sb.toString());
        evidenceArea.setCaretPosition(0);

        detailPanel.show(result.mutatedPair(), result.intermediatePairs(), result.verifyPair());
    }

    public void reset() {
        model.clear();
        evidenceArea.setText("");
        detailPanel.clear();
        progressBar.setValue(0);
        statusLabel.setText("Idle");
    }

    public void addResult(ScanResult result) {
        model.addResult(result);
    }

    public void setProgress(int completed, int total) {
        SwingUtilities.invokeLater(() -> {
            progressBar.setMaximum(Math.max(total, 1));
            progressBar.setValue(completed);
            statusLabel.setText(completed + " / " + total);
        });
    }

    public void setStatus(String status) {
        SwingUtilities.invokeLater(() -> statusLabel.setText(status));
    }
}
