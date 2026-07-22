package com.massign.scanner.ui;

import com.massign.scanner.chain.ExtractionRule;
import com.massign.scanner.chain.StepChainer;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class StepExtractionRulesPanel extends JPanel {

    public interface RequestResponseSource {

        String currentRequestText();

        String currentResponseText();
    }

    private final RequestResponseSource source;
    private final JPanel rowsPanel = new JPanel();
    private final List<Row> rows = new ArrayList<>();

    public StepExtractionRulesPanel(RequestResponseSource source) {
        this.source = source;
        setLayout(new BorderLayout(2, 2));

        rowsPanel.setLayout(new BoxLayout(rowsPanel, BoxLayout.Y_AXIS));
        add(rowsPanel, BorderLayout.CENTER);

        JButton addButton = new JButton("+ Add extraction");
        addButton.setToolTipText("Capture a value from this step's own request or response via regex, and make it available to later steps as {{parameterName}}.");
        addButton.addActionListener(e -> addRow(new ExtractionRule("", ExtractionRule.Source.RESPONSE, "")));
        JPanel addRow = new JPanel(new FlowLayout(FlowLayout.LEFT));
        addRow.add(addButton);
        add(addRow, BorderLayout.SOUTH);
    }

    private void addRow(ExtractionRule initial) {
        Row row = new Row(initial);
        rows.add(row);
        rowsPanel.add(row.component());
        rowsPanel.revalidate();
        rowsPanel.repaint();
        row.refreshPreview();
    }

    public List<ExtractionRule> rules() {
        return rows.stream().map(Row::toRule).toList();
    }

    public void setRules(List<ExtractionRule> rules) {
        rows.clear();
        rowsPanel.removeAll();
        rowsPanel.revalidate();
        rowsPanel.repaint();
        for (ExtractionRule rule : rules) {
            addRow(rule);
        }
    }

    public void refreshPreviews() {
        rows.forEach(Row::refreshPreview);
    }

    private final class Row {
        private final JTextField nameField = new JTextField(10);
        private final JComboBox<ExtractionRule.Source> sourceCombo = new JComboBox<>(ExtractionRule.Source.values());
        private final JTextField regexField = new JTextField(18);
        private final JLabel previewLabel = new JLabel(" ");
        private final JPanel panel = new JPanel(new BorderLayout(4, 0));

        Row(ExtractionRule initial) {
            nameField.setText(initial.parameterName());
            sourceCombo.setSelectedItem(initial.source());
            regexField.setText(initial.regex());
            previewLabel.setFont(previewLabel.getFont().deriveFont(Font.ITALIC));

            DocumentListener liveListener = new DocumentListener() {
                @Override public void insertUpdate(DocumentEvent e) { refreshPreview(); }
                @Override public void removeUpdate(DocumentEvent e) { refreshPreview(); }
                @Override public void changedUpdate(DocumentEvent e) { refreshPreview(); }
            };
            regexField.getDocument().addDocumentListener(liveListener);
            nameField.getDocument().addDocumentListener(liveListener);
            sourceCombo.addActionListener(e -> refreshPreview());

            JButton removeButton = new JButton("✕");
            removeButton.setToolTipText("Remove this extraction rule");
            removeButton.addActionListener(e -> {
                rows.remove(this);
                rowsPanel.remove(panel);
                rowsPanel.revalidate();
                rowsPanel.repaint();
            });

            JPanel fields = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 2));
            fields.add(new JLabel("Param:"));
            fields.add(nameField);
            fields.add(new JLabel("From:"));
            fields.add(sourceCombo);
            fields.add(new JLabel("Regex (group 1):"));
            fields.add(regexField);
            fields.add(removeButton);

            panel.add(fields, BorderLayout.NORTH);
            panel.add(previewLabel, BorderLayout.SOUTH);
        }

        void refreshPreview() {
            String name = nameField.getText();
            String regex = regexField.getText();
            if (name == null || name.isBlank() || regex == null || regex.isBlank()) {
                previewLabel.setText(" ");
                return;
            }

            ExtractionRule.Source selected = (ExtractionRule.Source) sourceCombo.getSelectedItem();
            boolean fromRequest = selected == ExtractionRule.Source.REQUEST;
            String text = fromRequest ? source.currentRequestText() : source.currentResponseText();
            if (text == null) {
                previewLabel.setText("Extracted: (no " + (fromRequest ? "request" : "response") + " yet)");
                return;
            }

            Optional<String> value = StepChainer.extract(regex, text);
            previewLabel.setText(value.map(v -> "Extracted: " + truncate(v)).orElse("Extracted: (no match)"));
        }

        ExtractionRule toRule() {
            return new ExtractionRule(nameField.getText(), (ExtractionRule.Source) sourceCombo.getSelectedItem(), regexField.getText());
        }

        Component component() {
            return panel;
        }
    }

    private static String truncate(String value) {
        if (value == null) {
            return "";
        }
        return value.length() > 60 ? value.substring(0, 60) + "…" : value;
    }
}
