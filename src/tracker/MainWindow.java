package tracker;

import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.icons.FlatSearchIcon;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.MatteBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableRowSorter;
import java.awt.*;
import java.awt.datatransfer.DataFlavor;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.io.IOException;
import java.nio.file.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class MainWindow extends JFrame {
    private static final Set<String> IMPORTABLE =
            Set.of(".pdf", ".png", ".jpg", ".jpeg", ".webp", ".gif", ".bmp", ".docx", ".doc", ".txt", ".md", ".pptx");
    static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);

    private final AchievementStore store;
    private final Model model = new Model();

    // view state (survives theme switches / rebuilds)
    private String view = "dashboard";          // "dashboard" or "list"
    private Category categoryFilter = null;      // null = all
    private String yearFilter = "All";
    private String searchText = "";

    // components (recreated by buildUI)
    private JPanel sidebarHolder, dashboardHolder, centerCards, listCards;
    private JLabel pageTitle, pageSubtitle, listCount;
    private JTable table;
    private TableRowSorter<Model> sorter;
    private JComboBox<String> yearCombo;
    private JTextField search;
    private boolean updatingCombo;

    public MainWindow(AchievementStore store) {
        super("Achievement Tracker");
        this.store = store;
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setIconImage(Theme.windowIcon());
        setMinimumSize(new Dimension(980, 600));
        setSize(1240, 760);
        setLocationRelativeTo(null);
        buildUI();
        SwingUtilities.invokeLater(() -> scanInbox(false));
    }

    // =====================================================================
    // Layout
    // =====================================================================

    private void buildUI() {
        model.rows = new ArrayList<>(store.all());

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.page());

        sidebarHolder = new JPanel(new BorderLayout());
        root.add(sidebarHolder, BorderLayout.WEST);

        JPanel main = new JPanel(new BorderLayout(0, 18));
        main.setOpaque(false);
        main.setBorder(new EmptyBorder(22, 28, 22, 28));
        main.add(buildHeader(), BorderLayout.NORTH);

        centerCards = new JPanel(new CardLayout());
        centerCards.setOpaque(false);
        dashboardHolder = new WidthTrackingPanel();
        dashboardHolder.setOpaque(false);
        JScrollPane dashScroll = new JScrollPane(dashboardHolder);
        dashScroll.setBorder(null);
        dashScroll.setOpaque(false);
        dashScroll.getViewport().setOpaque(false);
        dashScroll.getVerticalScrollBar().setUnitIncrement(16);
        centerCards.add(dashScroll, "dashboard");
        centerCards.add(buildListView(), "list");
        main.add(centerCards, BorderLayout.CENTER);

        root.add(main, BorderLayout.CENTER);
        TransferHandler drop = dropHandler();
        root.setTransferHandler(drop);
        table.setTransferHandler(drop);

        setContentPane(root);
        bindKeys(root);
        refresh();
        revalidate();
        repaint();
    }

    private JComponent buildHeader() {
        JPanel header = new JPanel(new BorderLayout(16, 0));
        header.setOpaque(false);

        JPanel titles = new JPanel(new GridLayout(2, 1, 0, 2));
        titles.setOpaque(false);
        pageTitle = Theme.label("", "h1", Theme.text());
        pageSubtitle = Theme.label("", null, Theme.muted());
        titles.add(pageTitle);
        titles.add(pageSubtitle);
        header.add(titles, BorderLayout.WEST);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 6));
        actions.setOpaque(false);

        search = new JTextField(searchText, 18);
        search.putClientProperty("JTextField.placeholderText", "Search achievements…");
        search.putClientProperty("JTextField.leadingIcon", new FlatSearchIcon());
        search.putClientProperty("JTextField.showClearButton", true);
        search.putClientProperty("FlatLaf.style", "margin: 5,8,5,8");
        search.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { onSearch(); }
            public void removeUpdate(DocumentEvent e) { onSearch(); }
            public void changedUpdate(DocumentEvent e) { onSearch(); }
        });
        actions.add(search);

        JButton importBtn = Theme.outlineButton("Import…");
        JPopupMenu importMenu = new JPopupMenu();
        importMenu.add(menuItem("Certificate files…", this::importFiles));
        importMenu.add(menuItem("Whole folder…", this::importFolder));
        importMenu.addSeparator();
        importMenu.add(menuItem("Scan Inbox folder", () -> scanInbox(true)));
        importBtn.addActionListener(e -> importMenu.show(importBtn, 0, importBtn.getHeight() + 4));
        actions.add(importBtn);

        JButton add = Theme.primaryButton("+  Add achievement");
        add.addActionListener(e -> addManual());
        actions.add(add);

        header.add(actions, BorderLayout.EAST);
        return header;
    }

    private JComponent buildSidebar() {
        JPanel side = new JPanel(new BorderLayout());
        side.setBackground(Theme.sidebar());
        side.setPreferredSize(new Dimension(240, 0));
        side.setBorder(new MatteBorder(0, 0, 0, 1, Theme.border()));

        JPanel top = new JPanel();
        top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        top.setBorder(new EmptyBorder(22, 14, 10, 14));

        JLabel brand = Theme.label("Achievements", "h3", Theme.text());
        brand.setIcon(Theme.logo(30));
        brand.setIconTextGap(10);
        brand.setBorder(new EmptyBorder(0, 6, 4, 0));
        top.add(left(brand));
        JLabel tag = Theme.label("Engineering journey", "small", Theme.muted());
        tag.setBorder(new EmptyBorder(0, 46, 20, 0));
        top.add(left(tag));

        top.add(new NavItem("Dashboard", null, -1, "dashboard".equals(view), () -> showView("dashboard", null)));
        top.add(new NavItem("All achievements", null, model.rows.size(),
                "list".equals(view) && categoryFilter == null, () -> showView("list", null)));

        JLabel section = Theme.label("CATEGORIES", "mini", Theme.muted());
        section.setFont(section.getFont().deriveFont(Font.BOLD));
        section.setBorder(new EmptyBorder(20, 10, 8, 0));
        top.add(left(section));

        Map<Category, Long> counts = counts();
        for (Category c : Category.values()) {
            long n = counts.getOrDefault(c, 0L);
            top.add(new NavItem(c.label(), Theme.color(c), (int) n,
                    "list".equals(view) && categoryFilter == c, () -> showView("list", c)));
        }
        JScrollPane topScroll = new JScrollPane(top);
        topScroll.setBorder(null);
        topScroll.setOpaque(false);
        topScroll.getViewport().setOpaque(false);
        topScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        side.add(topScroll, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new GridLayout(0, 1, 0, 2));
        bottom.setOpaque(false);
        bottom.setBorder(new EmptyBorder(8, 14, 16, 14));
        JButton theme = Theme.ghostButton(Theme.isDark() ? "Switch to light mode" : "Switch to dark mode");
        theme.setHorizontalAlignment(SwingConstants.LEFT);
        theme.addActionListener(e -> toggleTheme());
        JButton folder = Theme.ghostButton("Open data folder");
        folder.setHorizontalAlignment(SwingConstants.LEFT);
        folder.addActionListener(e -> openFile(this, store.dataDir().toString()));
        theme.setForeground(Theme.muted());
        folder.setForeground(Theme.muted());
        bottom.add(folder);
        bottom.add(theme);
        side.add(bottom, BorderLayout.SOUTH);
        return side;
    }

    private JComponent buildListView() {
        Theme.RoundedPanel card = new Theme.RoundedPanel(new BorderLayout(), 16, Theme.card());
        card.setBorder(new EmptyBorder(6, 6, 6, 6));

        // toolbar
        JPanel bar = new JPanel(new BorderLayout());
        bar.setOpaque(false);
        bar.setBorder(new EmptyBorder(10, 12, 10, 12));
        JPanel leftBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        leftBar.setOpaque(false);
        leftBar.add(Theme.label("Year", null, Theme.muted()));
        yearCombo = new JComboBox<>();
        yearCombo.addActionListener(e -> {
            if (updatingCombo) return;
            Object y = yearCombo.getSelectedItem();
            yearFilter = y == null ? "All" : y.toString();
            applyFilter();
        });
        leftBar.add(yearCombo);
        listCount = Theme.label("", null, Theme.muted());
        listCount.setBorder(new EmptyBorder(0, 10, 0, 0));
        leftBar.add(listCount);
        bar.add(leftBar, BorderLayout.WEST);

        JPanel rightBar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        rightBar.setOpaque(false);
        JButton open = Theme.ghostButton("Open document");
        open.addActionListener(e -> { Achievement a = selected(); if (a != null) openFile(this, a.filePath); });
        JButton edit = Theme.ghostButton("Edit");
        edit.addActionListener(e -> editSelected());
        JButton del = Theme.ghostButton("Delete");
        del.setForeground(new Color(0xDC2626));
        del.addActionListener(e -> deleteSelected());
        JButton export = Theme.outlineButton("Export CSV");
        export.addActionListener(e -> exportCsv());
        rightBar.add(open);
        rightBar.add(edit);
        rightBar.add(del);
        rightBar.add(export);
        bar.add(rightBar, BorderLayout.EAST);
        card.add(bar, BorderLayout.NORTH);

        // table
        table = new JTable(model);
        sorter = new TableRowSorter<>(model);
        sorter.setComparator(0, Comparator.comparing((Achievement a) -> a.title.toLowerCase()));
        sorter.setComparator(1, Comparator.comparing((Achievement a) -> a.category.label()));
        sorter.setComparator(2, Comparator.nullsFirst(Comparator.<LocalDate>naturalOrder()));
        sorter.setSortKeys(List.of(new RowSorter.SortKey(2, SortOrder.DESCENDING)));
        table.setRowSorter(sorter);
        table.setRowHeight(56);
        table.setShowVerticalLines(false);
        table.setShowHorizontalLines(true);
        table.setGridColor(Theme.border());
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setFillsViewportHeight(true);
        table.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        table.getTableHeader().setReorderingAllowed(false);
        table.getTableHeader().putClientProperty("FlatLaf.style", "height: 34; font: bold");
        TableCellRenderer headerBase = table.getTableHeader().getDefaultRenderer();
        table.getTableHeader().setDefaultRenderer((t, v, s, f, r, c) -> {
            Component comp = headerBase.getTableCellRendererComponent(t, v, s, f, r, c);
            if (comp instanceof JLabel l) {
                l.setHorizontalAlignment(SwingConstants.LEFT);
                l.setHorizontalTextPosition(SwingConstants.LEFT);
                l.setBorder(new EmptyBorder(0, c == 0 ? 14 : 8, 0, 8));
                l.setForeground(Theme.muted());
            }
            return comp;
        });
        table.setDefaultRenderer(Object.class, new TextRenderer());
        table.getColumnModel().getColumn(0).setCellRenderer(new TitleRenderer());
        table.getColumnModel().getColumn(1).setCellRenderer(new PillRenderer());
        int[] widths = {420, 200, 110, 80, 90};
        for (int i = 0; i < widths.length; i++) table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        table.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e)) editSelected();
            }
            @Override public void mousePressed(MouseEvent e) { popup(e); }
            @Override public void mouseReleased(MouseEvent e) { popup(e); }
            private void popup(MouseEvent e) {
                if (!e.isPopupTrigger()) return;
                int r = table.rowAtPoint(e.getPoint());
                if (r >= 0 && !table.isRowSelected(r)) table.setRowSelectionInterval(r, r);
                JPopupMenu m = new JPopupMenu();
                m.add(menuItem("Edit", MainWindow.this::editSelected));
                m.add(menuItem("Open document", () -> { Achievement a = selected(); if (a != null) openFile(MainWindow.this, a.filePath); }));
                m.addSeparator();
                m.add(menuItem("Delete", MainWindow.this::deleteSelected));
                m.show(table, e.getX(), e.getY());
            }
        });
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(new MatteBorder(1, 0, 0, 0, Theme.border()));
        scroll.getViewport().setBackground(Theme.card());

        listCards = new JPanel(new CardLayout());
        listCards.setOpaque(false);
        listCards.add(scroll, "table");
        listCards.add(emptyState(), "empty");
        card.add(listCards, BorderLayout.CENTER);
        return card;
    }

    private JComponent emptyState() {
        JPanel p = new JPanel(new GridBagLayout());
        p.setOpaque(false);
        JPanel inner = new JPanel();
        inner.setOpaque(false);
        inner.setLayout(new BoxLayout(inner, BoxLayout.Y_AXIS));
        JLabel icon = new JLabel(Theme.logo(56));
        JLabel h = Theme.label("No achievements here yet", "h3", Theme.text());
        JLabel s = Theme.label("Drag certificates onto this window, or add one manually.", null, Theme.muted());
        JButton add = Theme.primaryButton("+  Add achievement");
        add.addActionListener(e -> addManual());
        for (JComponent c : new JComponent[]{icon, h, s, add}) {
            c.setAlignmentX(Component.CENTER_ALIGNMENT);
            inner.add(c);
            inner.add(Box.createVerticalStrut(10));
        }
        p.add(inner);
        return p;
    }

    // ---------- dashboard ----------

    private JComponent buildDashboard() {
        JPanel page = new JPanel(new GridBagLayout());
        page.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0; c.weightx = 1; c.fill = GridBagConstraints.HORIZONTAL; c.insets = new Insets(0, 0, 18, 0);

        Map<Category, Long> counts = counts();
        int thisYear = LocalDate.now().getYear();
        long yearCount = model.rows.stream().filter(a -> a.date != null && a.date.getYear() == thisYear).count();

        JPanel stats = new JPanel(new GridLayout(1, 0, 16, 0));
        stats.setOpaque(false);
        stats.add(statCard("Total achievements", model.rows.size(), Theme.ACCENT, () -> showView("list", null)));
        stats.add(statCard("This year (" + thisYear + ")", yearCount, new Color(0x0EA5E9), () -> {
            yearFilter = String.valueOf(thisYear);
            showView("list", null);
        }));
        Category[] featured = {Category.CERTIFICATION, Category.INTERNSHIP, Category.COMPETITION};
        String[] names = {"Certifications", "Internships", "Hackathons & contests"};
        for (int i = 0; i < featured.length; i++) {
            Category cat = featured[i];
            stats.add(statCard(names[i], counts.getOrDefault(cat, 0L), Theme.color(cat), () -> showView("list", cat)));
        }
        c.gridy = 0;
        page.add(stats, c);

        JPanel charts = new JPanel(new GridLayout(1, 2, 16, 0));
        charts.setOpaque(false);

        List<BarList.Bar> catBars = new ArrayList<>();
        counts.entrySet().stream()
                .sorted(Map.Entry.<Category, Long>comparingByValue().reversed())
                .forEach(e -> catBars.add(new BarList.Bar(e.getKey().label(), e.getValue(), Theme.color(e.getKey()),
                        () -> showView("list", e.getKey()))));
        charts.add(chartCard("By category", catBars));

        Map<String, Long> byYear = model.rows.stream().collect(Collectors.groupingBy(Achievement::yearLabel,
                () -> new TreeMap<>(Comparator.reverseOrder()), Collectors.counting()));
        List<BarList.Bar> yearBars = new ArrayList<>();
        byYear.forEach((y, n) -> yearBars.add(new BarList.Bar(y, n, Theme.ACCENT, () -> {
            yearFilter = y;
            showView("list", null);
        })));
        charts.add(chartCard("By year", yearBars));
        c.gridy = 1;
        page.add(charts, c);

        c.gridy = 2;
        page.add(recentCard(), c);

        c.gridy = 3; c.weighty = 1; c.fill = GridBagConstraints.BOTH;
        JPanel filler = new JPanel();
        filler.setOpaque(false);
        page.add(filler, c);
        return page;
    }

    private JComponent statCard(String label, long value, Color color, Runnable onClick) {
        Theme.RoundedPanel card = new Theme.RoundedPanel(new BorderLayout(0, 6), 16, Theme.card());
        card.setBorder(new EmptyBorder(16, 18, 16, 18));
        JLabel l = Theme.label(label, null, Theme.muted());
        l.setIcon(Theme.dot(color, 9));
        l.setIconTextGap(8);
        JLabel v = Theme.label(String.valueOf(value), "h00", Theme.text());
        card.add(l, BorderLayout.NORTH);
        card.add(v, BorderLayout.CENTER);
        clickable(card, onClick);
        return card;
    }

    private JComponent chartCard(String title, List<BarList.Bar> bars) {
        Theme.RoundedPanel card = new Theme.RoundedPanel(new BorderLayout(0, 12), 16, Theme.card());
        card.setBorder(new EmptyBorder(18, 20, 18, 20));
        card.add(Theme.label(title, "h3", Theme.text()), BorderLayout.NORTH);
        if (bars.isEmpty()) {
            card.add(Theme.label("No data yet", null, Theme.muted()), BorderLayout.CENTER);
        } else {
            card.add(new BarList(bars), BorderLayout.CENTER);
        }
        return card;
    }

    private JComponent recentCard() {
        Theme.RoundedPanel card = new Theme.RoundedPanel(new BorderLayout(0, 10), 16, Theme.card());
        card.setBorder(new EmptyBorder(18, 20, 12, 20));
        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        head.add(Theme.label("Recent achievements", "h3", Theme.text()), BorderLayout.WEST);
        JButton all = Theme.ghostButton("View all");
        all.setForeground(Theme.ACCENT);
        all.addActionListener(e -> showView("list", null));
        head.add(all, BorderLayout.EAST);
        card.add(head, BorderLayout.NORTH);

        List<Achievement> recent = model.rows.stream()
                .sorted(Comparator.comparing((Achievement a) -> a.date, Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(6).toList();
        JPanel list = new JPanel(new GridLayout(0, 1));
        list.setOpaque(false);
        if (recent.isEmpty()) {
            JPanel empty = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 8));
            empty.setOpaque(false);
            empty.add(Theme.label("Nothing yet. Click \"Add achievement\" or drag certificates onto this window.",
                    null, Theme.muted()));
            list.add(empty);
        }
        for (Achievement a : recent) {
            JPanel row = new JPanel(new BorderLayout(14, 0)) {
                boolean hover;
                {
                    addMouseListener(new MouseAdapter() {
                        @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                        @Override public void mouseExited(MouseEvent e) { hover = false; repaint(); }
                    });
                }
                @Override protected void paintComponent(Graphics g) {
                    if (hover) {
                        Graphics2D g2 = (Graphics2D) g.create();
                        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                        g2.setColor(Theme.hover());
                        g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                        g2.dispose();
                    }
                }
            };
            row.setOpaque(false);
            row.setBorder(new EmptyBorder(8, 8, 8, 8));
            Theme.Pill pill = new Theme.Pill();
            pill.set(a.category);
            JPanel pillWrap = new JPanel(new GridBagLayout());
            pillWrap.setOpaque(false);
            pillWrap.setPreferredSize(new Dimension(190, 30));
            GridBagConstraints pc = new GridBagConstraints();
            pc.anchor = GridBagConstraints.WEST; pc.weightx = 1;
            pillWrap.add(pill, pc);
            JPanel text = new JPanel(new GridLayout(2, 1));
            text.setOpaque(false);
            text.add(Theme.label(a.title, "semibold", Theme.text()));
            text.add(Theme.label(a.issuer.isBlank() ? " " : a.issuer, "small", Theme.muted()));
            row.add(text, BorderLayout.CENTER);
            JLabel date = Theme.label(a.date == null ? "Undated" : a.date.format(DATE_FMT), null, Theme.muted());
            date.setPreferredSize(new Dimension(100, 20));
            date.setHorizontalAlignment(SwingConstants.RIGHT);
            JPanel east = new JPanel(new BorderLayout(14, 0));
            east.setOpaque(false);
            east.add(pillWrap, BorderLayout.CENTER);
            east.add(date, BorderLayout.EAST);
            row.add(east, BorderLayout.EAST);
            clickable(row, () -> edit(a));
            list.add(row);
        }
        card.add(list, BorderLayout.CENTER);
        return card;
    }

    private static void clickable(JComponent c, Runnable r) {
        c.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        c.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { if (SwingUtilities.isLeftMouseButton(e)) r.run(); }
        });
    }

    private static JComponent left(JComponent c) {
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        return c;
    }

    private static JMenuItem menuItem(String text, Runnable r) {
        JMenuItem m = new JMenuItem(text);
        m.addActionListener(e -> r.run());
        return m;
    }

    private void bindKeys(JComponent root) {
        InputMap im = root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap am = root.getActionMap();
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_N, Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx()), "add");
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F, Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx()), "find");
        am.put("add", new AbstractAction() { public void actionPerformed(java.awt.event.ActionEvent e) { addManual(); } });
        am.put("find", new AbstractAction() { public void actionPerformed(java.awt.event.ActionEvent e) { search.requestFocusInWindow(); } });
        table.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), "del");
        table.getActionMap().put("del", new AbstractAction() { public void actionPerformed(java.awt.event.ActionEvent e) { deleteSelected(); } });
    }

    // =====================================================================
    // State
    // =====================================================================

    private void showView(String v, Category cat) {
        view = v;
        categoryFilter = cat;
        if ("dashboard".equals(v)) yearFilter = "All";
        refresh();
    }

    private void onSearch() {
        searchText = search.getText().trim();
        if (!searchText.isEmpty() && "dashboard".equals(view)) {
            view = "list";
            refresh();
        } else {
            applyFilter();
        }
    }

    private void toggleTheme() {
        Theme.apply(!Theme.isDark());
        FlatLaf.updateUI();
        buildUI();
    }

    private void refresh() {
        model.rows = new ArrayList<>(store.all());
        model.fireTableDataChanged();

        sidebarHolder.removeAll();
        sidebarHolder.add(buildSidebar());
        dashboardHolder.removeAll();
        dashboardHolder.add(buildDashboard());

        // year combo
        updatingCombo = true;
        Set<String> years = model.rows.stream().map(Achievement::yearLabel)
                .collect(Collectors.toCollection(() -> new TreeSet<String>(Comparator.reverseOrder())));
        yearCombo.removeAllItems();
        yearCombo.addItem("All");
        years.forEach(yearCombo::addItem);
        if (!"All".equals(yearFilter) && !years.contains(yearFilter)) yearFilter = "All";
        yearCombo.setSelectedItem(yearFilter);
        updatingCombo = false;

        ((CardLayout) centerCards.getLayout()).show(centerCards, view);
        if ("dashboard".equals(view)) {
            pageTitle.setText("Dashboard");
            pageSubtitle.setText("Your engineering journey at a glance");
        } else {
            pageTitle.setText(categoryFilter == null ? "All achievements" : categoryFilter.label());
            pageSubtitle.setText(categoryFilter == null ? "Everything you've earned, sorted newest first"
                    : "Filtered by category");
        }
        applyFilter();
        sidebarHolder.revalidate();
        dashboardHolder.revalidate();
        getContentPane().repaint();
    }

    private void applyFilter() {
        Category cat = categoryFilter;
        String year = yearFilter;
        String q = searchText.toLowerCase();
        sorter.setRowFilter(new RowFilter<>() {
            @Override public boolean include(Entry<? extends Model, ? extends Integer> e) {
                Achievement a = e.getModel().rows.get(e.getIdentifier());
                if (cat != null && a.category != cat) return false;
                if (!"All".equals(year) && !a.yearLabel().equals(year)) return false;
                if (!q.isEmpty()) {
                    String all = (a.title + " " + a.issuer + " " + a.tags + " " + a.description + " "
                            + a.category.label() + " " + a.semester).toLowerCase();
                    return all.contains(q);
                }
                return true;
            }
        });
        int shown = table.getRowCount();
        listCount.setText(shown == 1 ? "1 achievement" : shown + " achievements");
        ((CardLayout) listCards.getLayout()).show(listCards, shown == 0 ? "empty" : "table");
    }

    private Map<Category, Long> counts() {
        return model.rows.stream().collect(Collectors.groupingBy(a -> a.category,
                () -> new EnumMap<>(Category.class), Collectors.counting()));
    }

    // =====================================================================
    // Actions
    // =====================================================================

    private void addManual() {
        Achievement base = new Achievement();
        if (categoryFilter != null) base.category = categoryFilter;
        Achievement a = new AchievementDialog(this, "Add achievement", base, false).showDialog();
        if (a != null) {
            try { store.add(a); } catch (IOException ex) { error(ex); }
            refresh();
        }
    }

    private void editSelected() {
        Achievement a = selected();
        if (a != null) edit(a);
    }

    private void edit(Achievement a) {
        Achievement edited = new AchievementDialog(this, "Edit achievement", a, false).showDialog();
        if (edited != null) {
            try { store.update(edited); } catch (IOException ex) { error(ex); }
            refresh();
        }
    }

    private void deleteSelected() {
        List<Achievement> sel = selectedAll();
        if (sel.isEmpty()) return;
        JCheckBox alsoFile = new JCheckBox("Also delete the stored document copies", false);
        Object[] msg = {"Delete " + sel.size() + " achievement(s)? This cannot be undone.", alsoFile};
        if (JOptionPane.showConfirmDialog(this, msg, "Delete", JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.WARNING_MESSAGE) != JOptionPane.OK_OPTION) return;
        try {
            for (Achievement a : sel) store.delete(a, alsoFile.isSelected());
        } catch (IOException ex) { error(ex); }
        refresh();
    }

    private void importFiles() {
        JFileChooser fc = new JFileChooser();
        fc.setMultiSelectionEnabled(true);
        fc.setDialogTitle("Select certificates / documents");
        if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            importPaths(Arrays.stream(fc.getSelectedFiles()).map(File::toPath).toList(), true);
        }
    }

    private void importFolder() {
        JFileChooser fc = new JFileChooser();
        fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        fc.setDialogTitle("Select a folder of certificates (sub-folders included)");
        if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            importPaths(List.of(fc.getSelectedFile().toPath()), true);
        }
    }

    /** Imports anything dropped into the Inbox folder. Runs automatically at startup. */
    private void scanInbox(boolean userTriggered) {
        List<Path> files = collect(List.of(store.inboxDir()));
        if (files.isEmpty()) {
            if (userTriggered) JOptionPane.showMessageDialog(this,
                    "The Inbox is empty.\n\nDrop certificates into:\n" + store.inboxDir()
                            + "\nand they will be organised automatically next time the app starts.",
                    "Scan Inbox", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        importPaths(files, userTriggered);
    }

    private void importPaths(List<Path> roots, boolean askToReview) {
        List<Path> files = collect(roots);
        if (files.isEmpty()) {
            JOptionPane.showMessageDialog(this, "No supported documents found.\nSupported: " + IMPORTABLE);
            return;
        }
        boolean review = false;
        if (askToReview) {
            Object[] options = {"Review each", "Import all automatically", "Cancel"};
            int choice = JOptionPane.showOptionDialog(this,
                    "Found " + files.size() + " document(s).\n\n"
                            + "Review each: check the auto-detected details before saving.\n"
                            + "Import all: save them straight away (you can edit later).",
                    "Import", JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, options, options[0]);
            if (choice < 0 || choice == 2) return;
            review = choice == 0;
        }

        int added = 0, dupes = 0, skipped = 0;
        Map<Category, Integer> byCat = new TreeMap<>();
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            for (int i = 0; i < files.size(); i++) {
                Path f = files.get(i);
                if (store.isDuplicate(f)) {
                    dupes++;
                    if (f.startsWith(store.inboxDir())) Files.deleteIfExists(f);
                    continue;
                }
                Achievement a = AutoClassifier.classify(f);
                if (review) {
                    String heading = "Review import " + (i + 1) + " of " + files.size() + " — " + f.getFileName();
                    a = new AchievementDialog(this, heading, a, true).showDialog();
                    if (a == null) { skipped++; continue; }
                }
                store.add(a);
                added++;
                byCat.merge(a.category, 1, Integer::sum);
            }
        } catch (IOException ex) {
            error(ex);
        } finally {
            setCursor(Cursor.getDefaultCursor());
        }
        refresh();

        StringBuilder msg = new StringBuilder("Imported " + added + " achievement(s).");
        byCat.forEach((c, n) -> msg.append("\n   • ").append(c.label()).append(": ").append(n));
        if (dupes > 0) msg.append("\n").append(dupes).append(" duplicate(s) ignored.");
        if (skipped > 0) msg.append("\n").append(skipped).append(" skipped.");
        msg.append("\n\nFiles were copied into:\n").append(store.dataDir().resolve("files"))
                .append("\norganised by Year / Category.");
        JOptionPane.showMessageDialog(this, msg.toString(), "Import complete", JOptionPane.INFORMATION_MESSAGE);
    }

    private static List<Path> collect(List<Path> roots) {
        List<Path> out = new ArrayList<>();
        for (Path r : roots) {
            if (Files.isDirectory(r)) {
                try (Stream<Path> s = Files.walk(r)) {
                    s.filter(Files::isRegularFile).filter(MainWindow::importable).sorted().forEach(out::add);
                } catch (IOException ignored) { }
            } else if (Files.isRegularFile(r) && importable(r)) {
                out.add(r);
            }
        }
        return out;
    }

    private static boolean importable(Path p) {
        String n = p.getFileName().toString();
        return !n.startsWith(".") && !n.startsWith("~$") && IMPORTABLE.contains(AchievementStore.extension(n));
    }

    private void exportCsv() {
        JFileChooser fc = new JFileChooser();
        fc.setSelectedFile(new File("achievements.csv"));
        if (fc.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            List<Achievement> visible = new ArrayList<>();
            for (int i = 0; i < table.getRowCount(); i++) visible.add(model.rows.get(table.convertRowIndexToModel(i)));
            try {
                store.exportCsv(fc.getSelectedFile().toPath(), visible);
                JOptionPane.showMessageDialog(this, "Exported " + visible.size() + " row(s).");
            } catch (IOException ex) { error(ex); }
        }
    }

    private TransferHandler dropHandler() {
        return new TransferHandler() {
            @Override public boolean canImport(TransferSupport s) {
                return s.isDataFlavorSupported(DataFlavor.javaFileListFlavor);
            }
            @SuppressWarnings("unchecked")
            @Override public boolean importData(TransferSupport s) {
                try {
                    List<File> dropped = (List<File>) s.getTransferable().getTransferData(DataFlavor.javaFileListFlavor);
                    SwingUtilities.invokeLater(() -> importPaths(dropped.stream().map(File::toPath).toList(), true));
                    return true;
                } catch (Exception e) {
                    return false;
                }
            }
        };
    }

    private Achievement selected() {
        if ("dashboard".equals(view)) return null;
        int r = table.getSelectedRow();
        if (r < 0) {
            JOptionPane.showMessageDialog(this, "Select an achievement first.");
            return null;
        }
        return model.rows.get(table.convertRowIndexToModel(r));
    }

    private List<Achievement> selectedAll() {
        List<Achievement> out = new ArrayList<>();
        for (int r : table.getSelectedRows()) out.add(model.rows.get(table.convertRowIndexToModel(r)));
        if (out.isEmpty()) JOptionPane.showMessageDialog(this, "Select an achievement first.");
        return out;
    }

    private void error(Exception ex) {
        JOptionPane.showMessageDialog(this, ex.toString(), "Error", JOptionPane.ERROR_MESSAGE);
    }

    static void openFile(Component parent, String path) {
        if (path == null || path.isBlank()) {
            JOptionPane.showMessageDialog(parent, "No document attached.");
            return;
        }
        File f = new File(path);
        if (!f.exists()) {
            JOptionPane.showMessageDialog(parent, "File not found:\n" + path);
            return;
        }
        try {
            Desktop.getDesktop().open(f);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(parent, "Could not open file:\n" + ex.getMessage());
        }
    }

    // =====================================================================
    // Sidebar item, bar chart, table model and renderers
    // =====================================================================

    /** Panel that always fits the scroll pane's width (scrolls vertically only). */
    private static class WidthTrackingPanel extends JPanel implements Scrollable {
        WidthTrackingPanel() { super(new BorderLayout()); }
        public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 16; }
        public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return r.height; }
        public boolean getScrollableTracksViewportWidth() { return true; }
        public boolean getScrollableTracksViewportHeight() {
            return getParent() != null && getParent().getHeight() > getPreferredSize().height;
        }
    }

    private static class NavItem extends JPanel {
        private boolean hover;
        private final boolean selected;

        NavItem(String text, Color dotColor, int count, boolean selected, Runnable onClick) {
            super(new BorderLayout(8, 0));
            this.selected = selected;
            setOpaque(false);
            setBorder(new EmptyBorder(7, 10, 7, 10));
            setAlignmentX(Component.LEFT_ALIGNMENT);
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));

            JLabel l = new JLabel(text);
            l.setForeground(selected ? Theme.ACCENT_HOVER : Theme.text());
            if (Theme.isDark() && selected) l.setForeground(new Color(0xC7D2FE));
            if (selected) l.setFont(l.getFont().deriveFont(Font.BOLD));
            l.setIcon(dotColor == null ? null : Theme.dot(dotColor, 9));
            l.setIconTextGap(10);
            add(l, BorderLayout.CENTER);
            if (count >= 0) {
                JLabel c = Theme.label(String.valueOf(count), "small", Theme.muted());
                add(c, BorderLayout.EAST);
            }
            clickable(this, onClick);
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                @Override public void mouseExited(MouseEvent e) { hover = false; repaint(); }
            });
        }

        @Override protected void paintComponent(Graphics g) {
            if (!selected && !hover) return;
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(selected ? Theme.navSel() : Theme.hover());
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
            g2.dispose();
        }
    }

    /** Horizontal bar chart; each row is clickable. */
    private static class BarList extends JComponent {
        record Bar(String label, long value, Color color, Runnable onClick) { }
        private static final int ROW = 30, LABEL_W = 170;
        private final List<Bar> bars;

        BarList(List<Bar> bars) {
            this.bars = bars;
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) {
                    int i = e.getY() / ROW;
                    if (i >= 0 && i < bars.size()) bars.get(i).onClick().run();
                }
            });
        }

        @Override public Dimension getPreferredSize() { return new Dimension(300, bars.size() * ROW); }
        @Override public Dimension getMinimumSize() { return new Dimension(120, bars.size() * ROW); }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_LCD_HRGB);
            g2.setFont(UIManager.getFont("defaultFont"));
            FontMetrics fm = g2.getFontMetrics();
            long max = bars.stream().mapToLong(Bar::value).max().orElse(1);
            int labelW = Math.min(LABEL_W, getWidth() / 2);
            int barX = labelW + 8, barMaxW = Math.max(10, getWidth() - barX - 40);
            for (int i = 0; i < bars.size(); i++) {
                Bar b = bars.get(i);
                int y = i * ROW, mid = y + ROW / 2;
                g2.setColor(Theme.text());
                String label = b.label();
                while (fm.stringWidth(label) > labelW && label.length() > 3) label = label.substring(0, label.length() - 2);
                if (!label.equals(b.label())) label = label + "…";
                g2.drawString(label, 0, mid + fm.getAscent() / 2 - 2);
                g2.setColor(Theme.hover());
                g2.fillRoundRect(barX, mid - 5, barMaxW, 10, 10, 10);
                g2.setColor(b.color());
                int w = (int) Math.max(10, barMaxW * (double) b.value() / max);
                g2.fillRoundRect(barX, mid - 5, w, 10, 10, 10);
                g2.setColor(Theme.muted());
                String v = String.valueOf(b.value());
                g2.drawString(v, getWidth() - fm.stringWidth(v), mid + fm.getAscent() / 2 - 2);
            }
            g2.dispose();
        }
    }

    static class Model extends AbstractTableModel {
        List<Achievement> rows = new ArrayList<>();
        private final String[] cols = {"Achievement", "Category", "Date", "Semester", "Source"};

        @Override public int getRowCount() { return rows.size(); }
        @Override public int getColumnCount() { return cols.length; }
        @Override public String getColumnName(int c) { return cols[c]; }
        @Override public Class<?> getColumnClass(int c) {
            return switch (c) { case 0, 1 -> Achievement.class; case 2 -> LocalDate.class; default -> String.class; };
        }

        @Override public Object getValueAt(int r, int c) {
            Achievement a = rows.get(r);
            return switch (c) {
                case 0, 1 -> a;
                case 2 -> a.date;
                case 3 -> a.semester;
                default -> a.source.startsWith("Auto") ? "Auto" : "Manual";
            };
        }
    }

    private static Color rowBg(JTable t, boolean sel) {
        return sel ? t.getSelectionBackground() : Theme.card();
    }

    /** Two-line cell: bold title + muted issuer / document type. */
    private static class TitleRenderer extends JPanel implements TableCellRenderer {
        private final JLabel title = new JLabel();
        private final JLabel sub = new JLabel();

        TitleRenderer() {
            super(new GridLayout(2, 1));
            setBorder(new EmptyBorder(8, 14, 8, 8));
            title.putClientProperty("FlatLaf.styleClass", "semibold");
            sub.putClientProperty("FlatLaf.styleClass", "small");
            add(title);
            add(sub);
        }

        @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean focus, int r, int c) {
            Achievement a = (Achievement) v;
            title.setText(a.title);
            String ext = a.filePath.isBlank() ? "" : AchievementStore.extension(a.filePath).replace(".", "").toUpperCase();
            String s = a.issuer.isBlank() ? "" : a.issuer;
            if (!ext.isEmpty()) s = s.isEmpty() ? ext + " attached" : s + "  ·  " + ext;
            sub.setText(s.isEmpty() ? " " : s);
            setBackground(rowBg(t, sel));
            title.setForeground(sel ? t.getSelectionForeground() : Theme.text());
            sub.setForeground(Theme.muted());
            setToolTipText(a.description.isBlank() ? null : "<html><body style='width:300px'>" + a.description + "</body></html>");
            return this;
        }
    }

    private static class PillRenderer extends JPanel implements TableCellRenderer {
        private final Theme.Pill pill = new Theme.Pill();

        PillRenderer() {
            super(new GridBagLayout());
            GridBagConstraints c = new GridBagConstraints();
            c.anchor = GridBagConstraints.WEST; c.weightx = 1;
            add(pill, c);
            setBorder(new EmptyBorder(0, 8, 0, 8));
        }

        @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean focus, int r, int c) {
            pill.set(((Achievement) v).category);
            setBackground(rowBg(t, sel));
            return this;
        }
    }

    private static class TextRenderer extends DefaultTableCellRenderer {
        @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean focus, int r, int c) {
            String text = v instanceof LocalDate d ? d.format(DATE_FMT) : (v == null || v.toString().isBlank() ? "—" : v.toString());
            super.getTableCellRendererComponent(t, text, sel, false, r, c);
            setBorder(new EmptyBorder(0, 8, 0, 8));
            setBackground(rowBg(t, sel));
            setForeground(sel ? t.getSelectionForeground() : (c == 2 ? Theme.text() : Theme.muted()));
            return this;
        }
    }
}
