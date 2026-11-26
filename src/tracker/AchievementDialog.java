package tracker;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.MatteBorder;
import java.awt.*;
import java.io.File;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/** Form for adding or editing one achievement. */
public class AchievementDialog extends JDialog {
    private final JTextField title = new JTextField(30);
    private final JComboBox<Category> category = new JComboBox<>(Category.values());
    private final JTextField issuer = new JTextField(30);
    private final JTextField date = new JTextField(10);
    private final JComboBox<String> semester = new JComboBox<>(new String[]{
            "", "Sem 1", "Sem 2", "Sem 3", "Sem 4", "Sem 5", "Sem 6", "Sem 7", "Sem 8"});
    private final JTextField tags = new JTextField(30);
    private final JTextArea description = new JTextArea(4, 30);
    private final JTextField file = new JTextField(24);
    private final JLabel error = new JLabel(" ");

    private final Achievement base;
    private Achievement result;

    public AchievementDialog(Window owner, String heading, Achievement a, boolean allowSkip) {
        super(owner, heading, ModalityType.APPLICATION_MODAL);
        this.base = a;

        title.setText(a.title);
        category.setSelectedItem(a.category);
        issuer.setText(a.issuer);
        date.setText(a.date == null ? "" : a.date.toString());
        semester.setSelectedItem(a.semester == null ? "" : a.semester);
        tags.setText(a.tags);
        description.setText(a.description);
        description.setLineWrap(true);
        description.setWrapStyleWord(true);
        file.setText(a.filePath);

        title.putClientProperty("JTextField.placeholderText", "e.g. AWS Cloud Practitioner");
        issuer.putClientProperty("JTextField.placeholderText", "e.g. Coursera, NPTEL, Infosys");
        date.putClientProperty("JTextField.placeholderText", "yyyy-mm-dd");
        tags.putClientProperty("JTextField.placeholderText", "e.g. cloud, python, team lead");
        file.putClientProperty("JTextField.placeholderText", "No document attached");
        description.putClientProperty("JTextArea.placeholderText", "What did you do or learn?");

        category.setRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> l, Object v, int i, boolean s, boolean f) {
                super.getListCellRendererComponent(l, v, i, s, f);
                if (v instanceof Category c) setIcon(Theme.dot(Theme.color(c), 9));
                setIconTextGap(8);
                return this;
            }
        });

        // ----- header -----
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(Theme.card());
        header.setBorder(new EmptyBorder(18, 22, 6, 22));
        String h = heading.startsWith("Review") ? "Review imported document" : heading;
        header.add(Theme.label(h, "h2", Theme.text()), BorderLayout.NORTH);
        String sub = heading.startsWith("Review") ? heading.replace("Review import ", "Document ")
                : "Fields marked * are required";
        header.add(Theme.label(sub, null, Theme.muted()), BorderLayout.SOUTH);

        // ----- form -----
        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(Theme.card());
        form.setBorder(new EmptyBorder(8, 22, 8, 22));
        GridBagConstraints c = new GridBagConstraints();
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        c.insets = new Insets(0, 0, 10, 0);
        c.gridx = 0; c.gridwidth = 3;

        int y = 0;
        c.gridy = y++; form.add(field("Title *", title), c);

        JPanel row = new JPanel(new GridLayout(1, 3, 10, 0));
        row.setOpaque(false);
        row.add(field("Category", category));
        row.add(field("Date", date));
        row.add(field("Semester", semester));
        c.gridy = y++; form.add(row, c);

        c.gridy = y++; form.add(field("Issuer / Organisation", issuer), c);
        c.gridy = y++; form.add(field("Tags", tags), c);
        JScrollPane descScroll = new JScrollPane(description);
        c.gridy = y++; form.add(field("Description", descScroll), c);

        JPanel fileRow = new JPanel(new BorderLayout(6, 0));
        fileRow.setOpaque(false);
        fileRow.add(file, BorderLayout.CENTER);
        JPanel fileButtons = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        fileButtons.setOpaque(false);
        JButton browse = Theme.outlineButton("Browse…");
        browse.addActionListener(e -> browse());
        JButton open = Theme.ghostButton("Open");
        open.addActionListener(e -> MainWindow.openFile(this, file.getText()));
        fileButtons.add(browse);
        fileButtons.add(open);
        fileRow.add(fileButtons, BorderLayout.EAST);
        c.gridy = y++; form.add(field("Certificate / document", fileRow), c);

        error.setForeground(new Color(0xDC2626));
        c.gridy = y; c.insets = new Insets(0, 0, 0, 0);
        form.add(error, c);

        // ----- footer -----
        JButton save = Theme.primaryButton("Save");
        save.addActionListener(e -> onSave());
        JButton cancel = Theme.outlineButton(allowSkip ? "Skip" : "Cancel");
        cancel.addActionListener(e -> dispose());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.setBackground(Theme.page());
        buttons.setBorder(BorderFactory.createCompoundBorder(
                new MatteBorder(1, 0, 0, 0, Theme.border()), new EmptyBorder(12, 22, 12, 22)));
        buttons.add(cancel);
        buttons.add(save);

        getRootPane().setDefaultButton(save);
        getRootPane().registerKeyboardAction(e -> dispose(),
                KeyStroke.getKeyStroke("ESCAPE"), JComponent.WHEN_IN_FOCUSED_WINDOW);

        JPanel content = new JPanel(new BorderLayout());
        content.setBackground(Theme.card());
        content.add(header, BorderLayout.NORTH);
        content.add(form, BorderLayout.CENTER);
        content.add(buttons, BorderLayout.SOUTH);
        setContentPane(content);
        pack();
        setMinimumSize(new Dimension(560, getHeight()));
        setLocationRelativeTo(owner);
    }

    private static JComponent field(String label, JComponent input) {
        JPanel p = new JPanel(new BorderLayout(0, 4));
        p.setOpaque(false);
        JLabel l = Theme.label(label, null, Theme.muted());
        l.setFont(l.getFont().deriveFont(Font.BOLD, l.getFont().getSize2D() - 1f));
        p.add(l, BorderLayout.NORTH);
        p.add(input, BorderLayout.CENTER);
        return p;
    }

    private void browse() {
        JFileChooser fc = new JFileChooser();
        if (!file.getText().isBlank()) fc.setSelectedFile(new File(file.getText()));
        if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            file.setText(fc.getSelectedFile().getAbsolutePath());
            if (title.getText().isBlank()) {
                Achievement guess = AutoClassifier.classify(fc.getSelectedFile().toPath());
                title.setText(guess.title);
                category.setSelectedItem(guess.category);
                if (issuer.getText().isBlank()) issuer.setText(guess.issuer);
                if (date.getText().isBlank() && guess.date != null) date.setText(guess.date.toString());
            }
        }
    }

    private void onSave() {
        title.putClientProperty("JComponent.outline", null);
        date.putClientProperty("JComponent.outline", null);
        if (title.getText().isBlank()) {
            title.putClientProperty("JComponent.outline", "error");
            error.setText("Please enter a title.");
            title.requestFocusInWindow();
            return;
        }
        LocalDate d = null;
        if (!date.getText().isBlank()) {
            try {
                d = LocalDate.parse(date.getText().trim());
            } catch (DateTimeParseException ex) {
                date.putClientProperty("JComponent.outline", "error");
                error.setText("Date must look like 2025-03-14.");
                date.requestFocusInWindow();
                return;
            }
        }
        Achievement a = base.copy();
        a.title = title.getText().trim();
        a.category = (Category) category.getSelectedItem();
        a.issuer = issuer.getText().trim();
        a.date = d;
        a.semester = (String) semester.getSelectedItem();
        a.tags = tags.getText().trim();
        a.description = description.getText().trim();
        a.filePath = file.getText().trim();
        result = a;
        dispose();
    }

    /** Shows the dialog; returns the edited achievement, or null if cancelled/skipped. */
    public Achievement showDialog() {
        setVisible(true);
        return result;
    }
}
