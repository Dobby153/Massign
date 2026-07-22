package com.massign.scanner.ui;

import com.massign.scanner.inject.InjectionOptions;

import javax.swing.*;
import java.awt.*;

public class OptionsPanel extends JPanel {

    private final JCheckBox overrideExistingBox = new JCheckBox("Override existing parameters");
    private final JCheckBox createMissingPathBox = new JCheckBox("Create missing JSON/XML path");
    private final JCheckBox injectQueryStringBox = new JCheckBox("Query string", true);
    private final JCheckBox injectBodyBox = new JCheckBox("Body", true);
    private final JCheckBox injectCookieBox = new JCheckBox("Cookie");
    private final JCheckBox injectAtAllLevelsBox = new JCheckBox("Inject at all JSON object levels (no explicit path)");
    private final JSpinner delaySpinner = new JSpinner(new SpinnerNumberModel(200, 0, 60_000, 50));
    private final JSpinner multipleStepCountSpinner = new JSpinner(new SpinnerNumberModel(2, 2, 8, 1));

    public OptionsPanel() {
        setLayout(new BorderLayout());
        setBorder(BorderFactory.createTitledBorder("Injection Options (applies to both Single and Multiple scans)"));

        JPanel form = new JPanel();
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));

        JPanel behaviorRow = new JPanel(new FlowLayout(FlowLayout.LEFT));
        behaviorRow.add(overrideExistingBox);
        createMissingPathBox.setToolTipText(
                "<html>Only relevant to a vault entry with a nested \"path\" (e.g. user.profile.role).<br>"
                        + "If any part of that path doesn't already exist in the JSON/XML body, checking this<br>"
                        + "creates the missing objects/elements along the way so the value can still be set.<br>"
                        + "Off by default: a path that doesn't match the body's real shape is silently skipped<br>"
                        + "instead of fabricating a structure the server was never going to accept anyway.</html>");
        behaviorRow.add(createMissingPathBox);
        form.add(behaviorRow);

        JPanel locationsHeaderRow = new JPanel(new FlowLayout(FlowLayout.LEFT));
        locationsHeaderRow.add(new JLabel("Injection locations:"));
        locationsHeaderRow.add(injectQueryStringBox);
        locationsHeaderRow.add(injectBodyBox);
        locationsHeaderRow.add(injectCookieBox);
        form.add(locationsHeaderRow);

        JPanel optionsRow2 = new JPanel(new FlowLayout(FlowLayout.LEFT));
        optionsRow2.add(injectAtAllLevelsBox);
        form.add(optionsRow2);

        JPanel delayRow = new JPanel(new FlowLayout(FlowLayout.LEFT));
        delayRow.add(new JLabel("Delay between requests (ms):"));
        delayRow.add(delaySpinner);
        form.add(delayRow);

        multipleStepCountSpinner.setToolTipText(
                "<html>How many requests the Multiple mode page's step chain has.<br>"
                        + "Step 1 is mutated per vault entry, the last step is verified against its baseline,<br>"
                        + "and any steps in between are relayed unmodified.</html>");
        JPanel stepCountRow = new JPanel(new FlowLayout(FlowLayout.LEFT));
        stepCountRow.add(new JLabel("Multiple mode — number of steps:"));
        stepCountRow.add(multipleStepCountSpinner);
        form.add(stepCountRow);

        add(form, BorderLayout.NORTH);
    }

    public InjectionOptions currentOptions() {
        return new InjectionOptions(
                overrideExistingBox.isSelected(),
                createMissingPathBox.isSelected(),
                injectQueryStringBox.isSelected(),
                injectBodyBox.isSelected(),
                injectAtAllLevelsBox.isSelected(),
                injectCookieBox.isSelected()
        );
    }

    public long currentDelayMillis() {
        return ((Number) delaySpinner.getValue()).longValue();
    }

    public int multipleStepCount() {
        return (Integer) multipleStepCountSpinner.getValue();
    }

    public void addMultipleStepCountChangeListener(Runnable listener) {
        multipleStepCountSpinner.addChangeListener(e -> listener.run());
    }
}
