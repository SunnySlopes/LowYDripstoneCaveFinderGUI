package sunnyslopes.lowydscavefinder;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.io.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import java.util.Locale;
import java.util.ResourceBundle;
import java.text.MessageFormat;

import static sunnyslopes.lowydscavefinder.LowYDripstoneCaveSearchRunner.DEFAULT_RIVER_WEIGHT;
import static sunnyslopes.lowydscavefinder.LowYDripstoneCaveSearchRunner.DEFAULT_MC_VERSION;
import static sunnyslopes.lowydscavefinder.LowYDripstoneCaveSearchRunner.SUPPORTED_MC_VERSIONS;

public class LowYDripstoneCaveFinderFrame extends JFrame {
    // ResourceBundle for internationalization
    private ResourceBundle messages;
    // Default for single-seed search (block coords); side = 131072
    private static final int DEFAULT_MIN_X = -65536;
    private static final int DEFAULT_MAX_X = 65535;
    private static final int DEFAULT_MIN_Z = -65536;
    private static final int DEFAULT_MAX_Z = 65535;
    // World border (block coords); side = 60000001
    private static final int BOUNDARY_MIN_X = -30000000;
    private static final int BOUNDARY_MAX_X = 30000000;
    private static final int BOUNDARY_MIN_Z = -30000000;
    private static final int BOUNDARY_MAX_Z = 30000000;
    // 默认值 - 从种子列表搜索（块坐标）
    private static final int DEFAULT_LIST_MIN_X = -4096;
    private static final int DEFAULT_LIST_MAX_X = 4095;
    private static final int DEFAULT_LIST_MIN_Z = -4096;
    private static final int DEFAULT_LIST_MAX_Z = 4095;

    /**
     * 默认模型（-62..-53、AFK=-39）的精确球壳分母，只用于下面这些**输入预设**的标定。
     * 运行期的面积 ↔ 占比换算一律走 {@link #currentFullArea}：层范围一改，满分随之变化。
     */
    private static final double RIVER_AREA_FULL = LowYDripstoneCaveSearchRunner.RIVER_AREA_FULL;
    /**
     * 加权总面积下限：快速模式 60%，精确模式 40%；上限 95%，占比同范围
     */
    private static final int MIN_RIVER_AREA_UI_FAST = (int) (RIVER_AREA_FULL * 0.60);
    private static final int MIN_RIVER_AREA_UI_PRECISE = (int) (RIVER_AREA_FULL * 0.40);
    /**
     * Default minimum weighted area: 70% of the full shell (34761).  The volume
     * integral scores ~2% below the old 3-layer majority vote, so 70% is the
     * product default requested after the B1 calibration.
     */
    private static final int DEFAULT_RIVER_AREA_UI = (int) (RIVER_AREA_FULL * 0.70);
    /** Area/ratio applied when resetting bounds to the world border. */
    private static final int WORLD_BORDER_RIVER_AREA_UI = (int) (RIVER_AREA_FULL * 0.90);
    private static final double WORLD_BORDER_RIVER_RATIO_UI = WORLD_BORDER_RIVER_AREA_UI / RIVER_AREA_FULL * 100.0;
    private static final int MAX_RIVER_AREA_UI = (int) (RIVER_AREA_FULL * 0.95);
    private static final double MIN_RIVER_RATIO_UI_FAST = MIN_RIVER_AREA_UI_FAST / RIVER_AREA_FULL * 100.0;
    private static final double MIN_RIVER_RATIO_UI_PRECISE = MIN_RIVER_AREA_UI_PRECISE / RIVER_AREA_FULL * 100.0;
    private static final double DEFAULT_RIVER_RATIO_UI = DEFAULT_RIVER_AREA_UI / RIVER_AREA_FULL * 100.0;
    private static final double MAX_RIVER_RATIO_UI = MAX_RIVER_AREA_UI / RIVER_AREA_FULL * 100.0;
    private static final int MIN_PIT_AREA_UI = (int) (RIVER_AREA_FULL * 0.80);
    private static final int DEFAULT_PIT_AREA_UI = (int) (RIVER_AREA_FULL * 0.90);
    private static final double MIN_PIT_RATIO_UI = MIN_PIT_AREA_UI / RIVER_AREA_FULL * 100.0;
    private static final double DEFAULT_PIT_RATIO_UI = DEFAULT_PIT_AREA_UI / RIVER_AREA_FULL * 100.0;
    private static final float DEFAULT_RIVER_WEIGHT_UI = 0.7f;

    // 精采样层范围（B1）：采样 yMin..yMax 的每一层，按体积积分取逐层平均
    private static final int DEFAULT_Y_MIN_UI = LowYDripstoneCaveSearchRunner.DEFAULT_Y_MIN;
    private static final int DEFAULT_Y_MAX_UI = LowYDripstoneCaveSearchRunner.DEFAULT_Y_MAX;
    private static final int Y_LIMIT_MIN_UI = LowYDripstoneCaveSearchRunner.Y_LIMIT_MIN;
    private static final int Y_LIMIT_MAX_UI = LowYDripstoneCaveSearchRunner.Y_LIMIT_MAX;
    private static final int MAX_Y_SPAN_UI = LowYDripstoneCaveSearchRunner.MAX_Y_SPAN;
    /** 软警告阈值（不阻断）：跨度 > 24 层会明显变慢；最低层高于 -58 不满足低Y农场前提。 */
    private static final int Y_SOFT_SPAN_UI = 24;
    private static final int Y_SOFT_MIN_UI = -58;
    /** 上界达到此值及以上时阻断启动：高于 y=58 的溶洞不会刷新溺尸。 */
    private static final int Y_DROWNED_SPAWN_HARD_MAX = 58;

    // 单种子搜索相关组件
    private JLabel searchSeedLabel;
    private JLabel searchThreadCountLabel;
    private JLabel searchMinRiverAreaLabel;
    private JLabel searchMinRiverRatioLabel;
    private JLabel searchRiverWeightLabel;
    private JCheckBox searchFastModeCheckBox;
    /** "Allow GPU" opt-in: the native side uses OpenCL only when this is on, the
     *  area gate passes and a usable device exists; otherwise it silently runs on
     *  the CPU with identical results. */
    private JCheckBox searchAllowGpuCheckBox;
    private JLabel searchMcVersionLabel;
    private JComboBox<String> searchMcVersionComboBox;
    private JLabel searchMinXLabel;
    private JLabel searchMaxXLabel;
    private JLabel searchMinZLabel;
    private JLabel searchMaxZLabel;
    private JLabel searchYMinLabel;
    private JLabel searchYMaxLabel;
    private JLabel searchLanguageLabel;
    private JTextField searchSeedField;
    private JTextField searchThreadCountField;
    private JTextField searchMinRiverAreaField;
    private JTextField searchMinRiverRatioField;
    private JTextField searchRiverWeightField;
    private JTextField searchYMinField;
    private JTextField searchYMaxField;
    private JTextField minXField;
    private JTextField maxXField;
    private JTextField minZField;
    private JTextField maxZField;
    private JCheckBox squareSideCheckBox;
    private JTextField squareSideField;
    private boolean squareSideUpdating = false;
    private JComboBox<String> languageComboBox;
    private boolean searchRiverParamUpdating = false;
    private JButton searchStartButton;
    private JButton searchPauseButton;
    private JButton searchStopButton;
    private JButton searchResetButton;
    private JButton searchResetToWorldBorderButton;
    private JButton searchExportButton;
    private JButton searchSortButton;
    private JProgressBar searchProgressBar;
    private JLabel searchElapsedTimeLabel;
    private JLabel searchRemainingTimeLabel;
    private JLabel searchCreditLabel;
    private JPanel searchRightPanel;
    private JTextArea searchResultArea;
    private JLabel listSearchCreditLabel;
    private JPanel listSearchRightPanel;
    private LowYDripstoneCaveSearchRunner searchRunner;
    private volatile boolean isSearchRunning = false;
    private volatile boolean isSearchPaused = false;
    private long lastSearchSeed = 0;
    private int lastSearchMinX = 0;
    private int lastSearchMaxX = 0;
    private int lastSearchMinZ = 0;
    private int lastSearchMaxZ = 0;
    private int lastSearchMinArea = 0;
    private int lastSearchThreadCount = 0;
    private int lastSearchYMin = DEFAULT_Y_MIN_UI;
    private int lastSearchYMax = DEFAULT_Y_MAX_UI;
    /**
     * Monotonic token: increment before clearing single-seed results, again on stop/done so any
     * invokeLater from a previous run sees token mismatch and does not append (fixes stale lines after new search).
     */
    private final AtomicLong singleSearchResultToken = new AtomicLong(0);
    private final AtomicLong listSearchResultToken = new AtomicLong(0);

    // 从种子列表搜索相关组件
    private JButton listSearchSeedFileButton;
    private JLabel listSearchSeedFileLabel;
    private JLabel listSearchSeedFileTitleLabel;
    private JLabel listSearchThreadCountLabel;
    private JLabel listSearchMinRiverAreaLabel;
    private JLabel listSearchMinRiverRatioLabel;
    private JLabel listSearchRiverWeightLabel;
    private JCheckBox listFastModeCheckBox;
    /** Same "Allow GPU" opt-in as the single-seed page; the list search is GPU capable. */
    private JCheckBox listAllowGpuCheckBox;
    private JLabel listMcVersionLabel;
    private JComboBox<String> listMcVersionComboBox;
    private JLabel listSearchMinXLabel;
    private JLabel listSearchMaxXLabel;
    private JLabel listSearchMinZLabel;
    private JLabel listSearchMaxZLabel;
    private JLabel listSearchYMinLabel;
    private JLabel listSearchYMaxLabel;
    private File selectedSeedFile;
    private JTextField listSearchThreadCountField;
    private JTextField listMinRiverAreaField;
    private JTextField listMinRiverRatioField;
    private JTextField listRiverWeightField;
    private JTextField listYMinField;
    private JTextField listYMaxField;
    private JTextField listMinXField;
    private JTextField listMaxXField;
    private JTextField listMinZField;
    private JTextField listMaxZField;
    private JCheckBox listSquareSideCheckBox;
    private JTextField listSquareSideField;
    private boolean listSquareSideUpdating = false;
    private boolean listRiverParamUpdating = false;
    private JButton listSearchStartButton;
    private JButton listSearchPauseButton;
    private JButton listSearchStopButton;
    private JButton listSearchResetButton;
    private JButton listSearchExportButton;
    private JButton listSearchExportSeedListButton;
    private JButton listSortByAreaButton;
    private JButton listSortByDistanceButton;
    private JProgressBar listSearchProgressBar;
    private JLabel listSearchElapsedTimeLabel;
    private JLabel listSearchRemainingTimeLabel;
    private JLabel listSearchCurrentSeedProgressLabel;
    private JTextArea listSearchResultArea;
    private LowYDripstoneCaveSearchRunner listSearchRunner;
    private volatile boolean isListSearchRunning = false;
    private volatile boolean isListSearchPaused = false;
    private int lastListSearchMinX = 0;
    private int lastListSearchMaxX = 0;
    private int lastListSearchMinZ = 0;
    private int lastListSearchMaxZ = 0;
    private int lastListSearchMinArea = 0;
    private int lastListSearchThreadCount = 0;
    private int lastListSearchYMin = DEFAULT_Y_MIN_UI;
    private int lastListSearchYMax = DEFAULT_Y_MAX_UI;
    // 存储每个种子的结果
    private final Map<Long, List<String>> seedResults = new HashMap<>();

    private JLabel pitSeedLabel;
    private JLabel pitThreadCountLabel;
    private JLabel pitMinRiverAreaLabel;
    private JLabel pitMinRiverRatioLabel;
    private JLabel pitMcVersionLabel;
    private JLabel pitLanguageLabel;
    private JLabel pitMinXLabel;
    private JLabel pitMaxXLabel;
    private JLabel pitMinZLabel;
    private JLabel pitMaxZLabel;
    private JLabel pitYMinLabel;
    private JLabel pitYMaxLabel;
    private JTextField pitSeedField;
    private JTextField pitThreadCountField;
    private JTextField pitMinRiverAreaField;
    private JTextField pitMinRiverRatioField;
    private JTextField pitMinXField;
    private JTextField pitMaxXField;
    private JTextField pitMinZField;
    private JTextField pitMaxZField;
    private JTextField pitYMinField;
    private JTextField pitYMaxField;
    private int lastPitYMin = DEFAULT_Y_MIN_UI;
    private int lastPitYMax = DEFAULT_Y_MAX_UI;
    private JCheckBox pitSquareSideCheckBox;
    private JTextField pitSquareSideField;
    private boolean pitSquareSideUpdating = false;
    private JComboBox<String> pitMcVersionComboBox;
    private JComboBox<String> pitLanguageComboBox;
    private boolean pitRiverParamUpdating = false;
    private boolean pitLanguageUpdating = false;
    private JButton pitStartButton;
    private JButton pitPauseButton;
    private JButton pitStopButton;
    private JButton pitResetButton;
    private JButton pitResetCoordinatesButton;
    private JTabbedPane tabbedPane;
    private JButton pitExportButton;
    private JButton pitSortButton;
    private JProgressBar pitProgressBar;
    private JLabel pitElapsedTimeLabel;
    private JLabel pitRemainingTimeLabel;
    private JLabel pitCreditLabel;
    private JPanel pitRightPanel;
    private JTextArea pitResultArea;
    private LowYDripstoneCaveSearchRunner pitSearchRunner;
    private volatile boolean isPitSearchRunning = false;
    private volatile boolean isPitSearchPaused = false;
    private final AtomicLong pitSearchResultToken = new AtomicLong(0);


    // 加载的字体
    private Font loadedFont = null;
    // 当前语言Locale
    private Locale currentLocale;

    public LowYDripstoneCaveFinderFrame() {
        // 初始化ResourceBundle，根据系统语言选择
        Locale systemLocale = Locale.getDefault();
        // 如果系统语言是中文（zh-cn、zh-hk、zh-tw），使用中文资源，否则使用英文
        if (systemLocale.getLanguage().equals("zh")) {
            String country = systemLocale.getCountry().toLowerCase();
            if (country.equals("cn") || country.equals("hk") || country.equals("tw")) {
                currentLocale = new Locale("zh", "CN");
            } else {
                currentLocale = new Locale("en", "US");
            }
        } else {
            currentLocale = new Locale("en", "US");
        }
        try {
            messages = ResourceBundle.getBundle("messages", currentLocale);
        } catch (Exception e) {
            // 如果加载失败，使用默认的英文
            currentLocale = new Locale("en", "US");
            messages = ResourceBundle.getBundle("messages", currentLocale);
        }

        setTitle(getString("window.title"));
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(new BorderLayout());

        // 设置窗口图标
        setWindowIcon();

        // 设置中文字体
        setChineseFont();

        // 创建标签页
        tabbedPane = new JTabbedPane();
        tabbedPane.addTab(getString("tab.singleSeedSearch"), createSingleSeedSearchPanel());
        tabbedPane.addTab(getString("tab.listSearch"), createListSearchPanel());
        tabbedPane.addTab(getString("tab.fullMapPitSearch"), createFullMapPitSearchPanel());
        add(tabbedPane, BorderLayout.CENTER);

        pack();
        setSize(1500, 1000);
        setLocationRelativeTo(null);
    }

    /** Credit 区域补充说明（不含内存估算与阶段列表） */
    private String buildCreditMemoryPhaseHtml() {
        StringBuilder sb = new StringBuilder();
        sb.append(getString("hint.samplingY")).append("<br>");
        sb.append(getString("hint.minRiverRatioRange")).append("<br>");
        sb.append(getString("hint.fastModeNote")).append("<br>");
        sb.append(getString("hint.outputHint"));
        return sb.toString();
    }

    private boolean isSearchFastMode() {
        return searchFastModeCheckBox == null || searchFastModeCheckBox.isSelected();
    }

    private boolean isListFastMode() {
        return listFastModeCheckBox == null || listFastModeCheckBox.isSelected();
    }

    private String selectedMcVersion(JComboBox<String> combo) {
        if (combo == null || combo.getSelectedItem() == null) {
            return DEFAULT_MC_VERSION;
        }
        return combo.getSelectedItem().toString();
    }

    private int minRiverAreaUi(boolean fastMode) {
        return fastMode ? MIN_RIVER_AREA_UI_FAST : MIN_RIVER_AREA_UI_PRECISE;
    }

    private double minRiverRatioUi(boolean fastMode) {
        return fastMode ? MIN_RIVER_RATIO_UI_FAST : MIN_RIVER_RATIO_UI_PRECISE;
    }

    /** 切换快速模式时：若下限升高则抬升当前面积/占比，并刷新说明文案 */
    private void onFastModeToggled(boolean searchTab) {
        if (searchTab) {
            syncSearchRatioFromArea();
            if (searchCreditLabel != null) {
                searchCreditLabel.setText(buildCreditText());
            }
        } else {
            syncListRatioFromArea();
            if (listSearchCreditLabel != null) {
                listSearchCreditLabel.setText(buildCreditText());
            }
        }
    }

    /**
     * 获取合并后的 credit 文本
     */
    private String buildCreditText() {
        return getString("credit.text", buildCreditMemoryPhaseHtml());
    }

    /**
     * 获取本地化字符串
     */
    private String getString(String key) {
        try {
            return messages.getString(key);
        } catch (Exception e) {
            return key; // 如果找不到，返回key本身
        }
    }

    /**
     * 获取格式化字符串
     */
    private String getString(String key, Object... args) {
        try {
            return MessageFormat.format(messages.getString(key), args);
        } catch (Exception e) {
            return key; // 如果找不到，返回key本身
        }
    }

    // 创建单种子搜索面板
    private JPanel createSingleSeedSearchPanel() {
        JPanel mainPanel = new JPanel(new BorderLayout());
        mainPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        // 左侧：输入和进度
        JPanel leftPanel = new JPanel(new BorderLayout());

        // 输入区域
        JPanel inputPanel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.anchor = GridBagConstraints.WEST;

        // Seed 输入
        gbc.gridx = 0;
        gbc.gridy = 0;
        searchSeedLabel = new JLabel(getString("label.seed"));
        searchSeedLabel.setFont(getLoadedFont());
        inputPanel.add(searchSeedLabel, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        searchSeedField = new JTextField("", 20);
        // 添加输入验证，非整数时提示
        searchSeedField.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusLost(java.awt.event.FocusEvent e) {
                validateIntegerInput(searchSeedField, getString("label.seed").replace(":", ""));
            }
        });
        inputPanel.add(searchSeedField, gbc);

        // Thread Count 输入
        gbc.gridx = 0;
        gbc.gridy = 1;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        searchThreadCountLabel = new JLabel(getString("label.threadCount"));
        searchThreadCountLabel.setFont(getLoadedFont());
        inputPanel.add(searchThreadCountLabel, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        searchThreadCountField = new JTextField(String.valueOf(Runtime.getRuntime().availableProcessors()), 20);
        // 添加输入验证，非整数时提示
        searchThreadCountField.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusLost(java.awt.event.FocusEvent e) {
                validateIntegerInput(searchThreadCountField, getString("label.threadCount").replace(":", ""));
            }
        });
        inputPanel.add(searchThreadCountField, gbc);

        // 最低河流面积
        gbc.gridx = 0;
        gbc.gridy = 2;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        searchMinRiverAreaLabel = new JLabel(getString("label.minRiverArea"));
        searchMinRiverAreaLabel.setFont(getLoadedFont());
        inputPanel.add(searchMinRiverAreaLabel, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        searchMinRiverAreaField = new JTextField(String.valueOf(DEFAULT_RIVER_AREA_UI), 20);
        searchMinRiverAreaField.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusLost(java.awt.event.FocusEvent e) {
                syncSearchRatioFromArea();
            }
        });
        inputPanel.add(searchMinRiverAreaField, gbc);

        // 最低河流群系占比
        gbc.gridx = 0;
        gbc.gridy = 3;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        searchMinRiverRatioLabel = new JLabel(getString("label.minRiverRatio"));
        searchMinRiverRatioLabel.setFont(getLoadedFont());
        inputPanel.add(searchMinRiverRatioLabel, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        searchMinRiverRatioField = new JTextField(String.format("%.2f", DEFAULT_RIVER_RATIO_UI), 20);
        searchMinRiverRatioField.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusLost(java.awt.event.FocusEvent e) {
                syncSearchAreaFromRatio();
            }
        });
        inputPanel.add(searchMinRiverRatioField, gbc);

        // 河流折算系数
        gbc.gridx = 0;
        gbc.gridy = 4;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        searchRiverWeightLabel = new JLabel(getString("label.riverWeight"));
        searchRiverWeightLabel.setFont(getLoadedFont());
        inputPanel.add(searchRiverWeightLabel, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        searchRiverWeightField = new JTextField(String.format("%.2f", DEFAULT_RIVER_WEIGHT_UI), 20);
        searchRiverWeightField.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusLost(java.awt.event.FocusEvent e) {
                validateRiverWeightInput(searchRiverWeightField);
            }
        });
        inputPanel.add(searchRiverWeightField, gbc);

        // 精采样 Y 范围下限（B1）
        gbc.gridx = 0;
        gbc.gridy = 6;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        searchYMinLabel = new JLabel(getString("label.yMin"));
        searchYMinLabel.setFont(getLoadedFont());
        inputPanel.add(searchYMinLabel, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        searchYMinField = new JTextField(String.valueOf(DEFAULT_Y_MIN_UI), 20);
        searchYMinField.setToolTipText(getString("hint.yRange"));
        inputPanel.add(searchYMinField, gbc);

        // 精采样 Y 范围上限（B1）
        gbc.gridx = 0;
        gbc.gridy = 5;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        searchYMaxLabel = new JLabel(getString("label.yMax"));
        searchYMaxLabel.setFont(getLoadedFont());
        inputPanel.add(searchYMaxLabel, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        searchYMaxField = new JTextField(String.valueOf(DEFAULT_Y_MAX_UI), 20);
        searchYMaxField.setToolTipText(getString("hint.yRange"));
        inputPanel.add(searchYMaxField, gbc);
        attachYRangeValidation(searchYMinField, searchYMaxField, this::syncSearchRatioFromArea);

        // MinX 输入
        gbc.gridx = 0;
        gbc.gridy = 7;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        JLabel minXLabel = new JLabel(getString("label.minX"));
        minXLabel.setFont(getLoadedFont());
        inputPanel.add(minXLabel, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        minXField = new JTextField(String.valueOf(DEFAULT_MIN_X), 20);
        // 添加输入验证，非整数时提示
        minXField.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusLost(java.awt.event.FocusEvent e) {
                validateIntegerInput(minXField, getString("label.minX").replace(":", ""));
            }
        });
        inputPanel.add(minXField, gbc);

        // MaxX 输入
        gbc.gridx = 0;
        gbc.gridy = 8;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        JLabel maxXLabel = new JLabel(getString("label.maxX"));
        maxXLabel.setFont(getLoadedFont());
        inputPanel.add(maxXLabel, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        maxXField = new JTextField(String.valueOf(DEFAULT_MAX_X), 20);
        maxXField.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusLost(java.awt.event.FocusEvent e) {
                validateIntegerInput(maxXField, getString("label.maxX").replace(":", ""));
            }
        });
        inputPanel.add(maxXField, gbc);

        // MinZ 输入
        gbc.gridx = 0;
        gbc.gridy = 9;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        JLabel minZLabel = new JLabel(getString("label.minZ"));
        minZLabel.setFont(getLoadedFont());
        inputPanel.add(minZLabel, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        minZField = new JTextField(String.valueOf(DEFAULT_MIN_Z), 20);
        minZField.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusLost(java.awt.event.FocusEvent e) {
                validateIntegerInput(minZField, getString("label.minZ").replace(":", ""));
            }
        });
        inputPanel.add(minZField, gbc);

        // MaxZ 输入
        gbc.gridx = 0;
        gbc.gridy = 10;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        JLabel maxZLabel = new JLabel(getString("label.maxZ"));
        maxZLabel.setFont(getLoadedFont());
        inputPanel.add(maxZLabel, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        maxZField = new JTextField(String.valueOf(DEFAULT_MAX_Z), 20);
        maxZField.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusLost(java.awt.event.FocusEvent e) {
                validateIntegerInput(maxZField, getString("label.maxZ").replace(":", ""));
            }
        });
        inputPanel.add(maxZField, gbc);

        // 正方形区域边长（勾选后按中心 0,0 填入 min/max）
        gbc.gridx = 0;
        gbc.gridy = 11;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        squareSideCheckBox = new JCheckBox(getString("label.squareSide"));
        squareSideCheckBox.setFont(getLoadedFont());
        inputPanel.add(squareSideCheckBox, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        long defaultSide = (long) DEFAULT_MAX_X - DEFAULT_MIN_X + 1;
        squareSideField = new JTextField(String.valueOf(defaultSide), 20);
        squareSideCheckBox.setSelected(true);
        squareSideCheckBox.addActionListener(e -> onSquareSideModeToggled());
        squareSideField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                applySquareSideToBounds();
            }

            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                applySquareSideToBounds();
            }

            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                applySquareSideToBounds();
            }
        });
        squareSideField.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusLost(java.awt.event.FocusEvent e) {
                validateIntegerInput(squareSideField, getString("label.squareSide").replace(":", ""));
            }
        });
        inputPanel.add(squareSideField, gbc);
        applyBoundFieldEnableState(true);
        applySquareSideToBounds();

        // Minecraft 版本
        gbc.gridx = 0;
        gbc.gridy = 12;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        searchMcVersionLabel = new JLabel(getString("label.mcVersion"));
        searchMcVersionLabel.setFont(getLoadedFont());
        inputPanel.add(searchMcVersionLabel, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        searchMcVersionComboBox = new JComboBox<>(SUPPORTED_MC_VERSIONS);
        searchMcVersionComboBox.setSelectedItem(DEFAULT_MC_VERSION);
        searchMcVersionComboBox.setFont(getLoadedFont());
        inputPanel.add(searchMcVersionComboBox, gbc);

        // 快速模式（语言选项上方）
        gbc.gridx = 0;
        gbc.gridy = 13;
        gbc.gridwidth = 2;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        searchFastModeCheckBox = new JCheckBox(getString("label.fastMode"), true);
        searchFastModeCheckBox.setFont(getLoadedFont());
        searchFastModeCheckBox.addActionListener(e -> onFastModeToggled(true));
        inputPanel.add(searchFastModeCheckBox, gbc);
        gbc.gridwidth = 1;

        // 允许调用 GPU（需要面积够大且有可用设备，否则静默走 CPU）
        gbc.gridx = 0;
        gbc.gridy = 14;
        gbc.gridwidth = 2;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        searchAllowGpuCheckBox = new JCheckBox(getString("label.allowGpu"), false);
        searchAllowGpuCheckBox.setFont(getLoadedFont());
        searchAllowGpuCheckBox.setToolTipText(getString("hint.allowGpuNote"));
        inputPanel.add(searchAllowGpuCheckBox, gbc);
        gbc.gridwidth = 1;

        // 语言选择下拉框
        gbc.gridx = 0;
        gbc.gridy = 15;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        searchLanguageLabel = new JLabel(getString("label.language"));
        searchLanguageLabel.setFont(getLoadedFont());
        inputPanel.add(searchLanguageLabel, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        String[] languageOptions = {"中文", "English"};
        languageComboBox = new JComboBox<>(languageOptions);
        // 根据当前语言设置默认选项
        if (currentLocale.getLanguage().equals("zh")) {
            languageComboBox.setSelectedIndex(0);
        } else {
            languageComboBox.setSelectedIndex(1);
        }
        languageComboBox.addActionListener(e -> changeLanguage());
        inputPanel.add(languageComboBox, gbc);

        // 按钮区域
        JPanel buttonPanel = new JPanel(new FlowLayout());
        searchStartButton = new JButton(getString("button.startSearch"));
        searchPauseButton = new JButton(getString("button.pause"));
        searchStopButton = new JButton(getString("button.stop"));
        searchResetButton = new JButton(getString("button.reset"));
        searchResetToWorldBorderButton = new JButton(getString("button.resetToWorldBorder"));
        searchPauseButton.setEnabled(false);
        searchStopButton.setEnabled(false);
        buttonPanel.add(searchStartButton);
        buttonPanel.add(searchPauseButton);
        buttonPanel.add(searchStopButton);
        buttonPanel.add(searchResetButton);
        buttonPanel.add(searchResetToWorldBorderButton);

        // Static credit text above buttons
        JPanel creditPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
        creditPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        searchCreditLabel = new JLabel(buildCreditText());
        searchCreditLabel.setFont(getLoadedFont()); // 使用加载的字体
        creditPanel.add(searchCreditLabel);

        // 将 credit 和按钮放在一个容器中，credit 在上，按钮在下
        JPanel creditButtonPanel = new JPanel(new BorderLayout());
        creditButtonPanel.add(creditPanel, BorderLayout.NORTH);
        creditButtonPanel.add(buttonPanel, BorderLayout.SOUTH);

        // 进度区域
        JPanel progressPanel = new JPanel(new GridBagLayout());
        GridBagConstraints pgc = new GridBagConstraints();
        pgc.insets = new Insets(5, 5, 5, 5);
        pgc.anchor = GridBagConstraints.WEST;
        pgc.fill = GridBagConstraints.HORIZONTAL;
        pgc.weightx = 1.0;

        pgc.gridx = 0;
        pgc.gridy = 0;
        pgc.gridwidth = 2;
        searchProgressBar = new JProgressBar(0, 100);
        searchProgressBar.setStringPainted(true);
        searchProgressBar.setString(getString("progress.format", 0, 0, 0.0));
        progressPanel.add(searchProgressBar, pgc);

        pgc.gridwidth = 1;
        pgc.gridy = 1;
        searchElapsedTimeLabel = new JLabel(getString("elapsedTime", formatTime(0)));
        progressPanel.add(searchElapsedTimeLabel, pgc);

        pgc.gridy = 3;
        searchRemainingTimeLabel = new JLabel(getString("remainingTime.calculating"));
        progressPanel.add(searchRemainingTimeLabel, pgc);

        leftPanel.add(inputPanel, BorderLayout.NORTH);
        leftPanel.add(creditButtonPanel, BorderLayout.CENTER);

        // Progress area in separate container (credit merged into label above)
        JPanel leftBottomPanel = new JPanel(new BorderLayout());
        leftBottomPanel.add(progressPanel, BorderLayout.NORTH);

        JPanel leftContainer = new JPanel(new BorderLayout());
        leftContainer.add(leftPanel, BorderLayout.CENTER);
        leftContainer.add(leftBottomPanel, BorderLayout.SOUTH);

        // 右侧：结果显示
        searchRightPanel = new JPanel(new BorderLayout());
        searchRightPanel.setBorder(BorderFactory.createTitledBorder(getString("result.border")));
        searchResultArea = new JTextArea();
        searchResultArea.setEditable(false);
        searchResultArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        JScrollPane scrollPane = new JScrollPane(searchResultArea);
        scrollPane.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_ALWAYS);
        JPanel exportSortPanel = new JPanel(new FlowLayout());
        searchExportButton = new JButton(getString("button.export"));
        searchExportButton.addActionListener(e -> exportSearchResults());
        searchSortButton = new JButton(getString("button.sort"));
        searchSortButton.addActionListener(e -> sortSearchResults());
        exportSortPanel.add(searchExportButton);
        exportSortPanel.add(searchSortButton);
        searchRightPanel.add(scrollPane, BorderLayout.CENTER);
        searchRightPanel.add(exportSortPanel, BorderLayout.SOUTH);

        // 使用 JSplitPane 分割
        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, leftContainer, searchRightPanel);
        splitPane.setDividerLocation(600);
        splitPane.setResizeWeight(0.5);

        mainPanel.add(splitPane, BorderLayout.CENTER);

        // 添加事件监听
        searchStartButton.addActionListener(e -> startSearch());
        searchPauseButton.addActionListener(e -> toggleSearchPause());
        searchStopButton.addActionListener(e -> stopSearch());
        searchResetButton.addActionListener(e -> resetSearchToDefaults());
        searchResetToWorldBorderButton.addActionListener(e -> resetSearchToWorldBorder());

        // 添加输入字段监听，检测参数变化
        addSearchParameterListeners();

        return mainPanel;
    }


    // 添加搜索参数监听器，检测参数变化（不包括线程数）
    private void addSearchParameterListeners() {
        // 种子变化监听（在已有监听器基础上添加检查）
        searchSeedField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                checkSearchParameterChange();
            }

            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                checkSearchParameterChange();
            }

            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                checkSearchParameterChange();
            }
        });

        // 最低河流面积/占比：仅 focusLost 时联动，避免输入时被覆盖

        // 坐标变化监听
        minXField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                checkSearchParameterChange();
            }

            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                checkSearchParameterChange();
            }

            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                checkSearchParameterChange();
            }
        });
        maxXField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                checkSearchParameterChange();
            }

            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                checkSearchParameterChange();
            }

            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                checkSearchParameterChange();
            }
        });
        minZField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                checkSearchParameterChange();
            }

            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                checkSearchParameterChange();
            }

            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                checkSearchParameterChange();
            }
        });
        maxZField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                checkSearchParameterChange();
            }

            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                checkSearchParameterChange();
            }

            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                checkSearchParameterChange();
            }
        });
    }

    // 检查搜索参数是否变化
    private void checkSearchParameterChange() {
        if (isSearchRunning && !isSearchPaused) {
            return; // 运行中且未暂停，不检查
        }

        if (!isSearchPaused) {
            return; // 未暂停，不检查
        }

        try {
            String seedText = searchSeedField.getText().trim();
            if (seedText.isEmpty()) {
                return;
            }
            long seed = Long.parseLong(seedText);
            int minArea = parseMinRiverArea(searchMinRiverAreaField, isSearchFastMode());
            if (minArea < 0) minArea = 0;
            int minX = Integer.parseInt(minXField.getText().trim());
            int maxX = Integer.parseInt(maxXField.getText().trim());
            int minZ = Integer.parseInt(minZField.getText().trim());
            int maxZ = Integer.parseInt(maxZField.getText().trim());
            YRange yRange = parseYRangeValues(searchYMinField, searchYMaxField);
            boolean yChanged = yRange != null
                    && (yRange.yMin() != lastSearchYMin || yRange.yMax() != lastSearchYMax);

            // 如果参数变化且处于暂停状态，重置进度（线程数变化不触发重置）
            if (minArea < 0) minArea = 0;
            if (seed != lastSearchSeed || minX != lastSearchMinX ||
                    maxX != lastSearchMaxX || minZ != lastSearchMinZ || maxZ != lastSearchMaxZ ||
                    minArea != lastSearchMinArea || yChanged) {
                if (yRange != null) {
                    lastSearchYMin = yRange.yMin();
                    lastSearchYMax = yRange.yMax();
                }
                if (searchRunner != null) {
                    searchRunner.stop();
                }
                isSearchRunning = false;
                isSearchPaused = false;
                searchStartButton.setEnabled(true);
                searchPauseButton.setEnabled(false);
                searchPauseButton.setText(getString("button.pause"));
                searchStopButton.setEnabled(false);
                searchResetButton.setEnabled(true);
                if (searchResetToWorldBorderButton != null) searchResetToWorldBorderButton.setEnabled(true);
                searchSeedField.setEnabled(true);
                searchThreadCountField.setEnabled(true);
                searchMinRiverAreaField.setEnabled(true);
                searchMinRiverRatioField.setEnabled(true);
                searchRiverWeightField.setEnabled(true);
                setYRangeFieldsEnabled(true, false);
                if (searchFastModeCheckBox != null) searchFastModeCheckBox.setEnabled(true);
                if (searchAllowGpuCheckBox != null) searchAllowGpuCheckBox.setEnabled(true);
                if (searchMcVersionComboBox != null) searchMcVersionComboBox.setEnabled(true);
                applyBoundFieldEnableState(true);
                if (languageComboBox != null) {
                    languageComboBox.setEnabled(true);
                }
                searchResultArea.setText("");
                searchProgressBar.setIndeterminate(false);
                searchProgressBar.setValue(0);
                searchProgressBar.setString(getString("progress.format", 0, 0, 0.0));
                searchRemainingTimeLabel.setText(getString("remainingTime.reset"));
            }
        } catch (NumberFormatException e) {
            // 忽略无效输入
        }
    }


    // 验证整数输入
    private void validateIntegerInput(JTextField field, String fieldName) {
        String text = field.getText().trim();
        if (text.isEmpty()) {
            return; // 空值不验证，会在开始运行时验证
        }
        try {
            // 尝试解析为double，检查是否为整数
            double value = Double.parseDouble(text);
            if (value != Math.floor(value)) {
                JOptionPane.showMessageDialog(this, getString("validation.integerRequired", fieldName), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                field.requestFocus();
            }
        } catch (NumberFormatException e) {
            // 不是数字，会在开始运行时验证
        }
    }

    /**
     * 单种子 Tab：根据面积同步占比（仅 Tab 内联动），面积限制在当前模式允许的下限～95%
     */
    private void syncSearchRatioFromArea() {
        if (searchRiverParamUpdating || searchMinRiverAreaField == null || searchMinRiverRatioField == null) return;
        try {
            int minArea = minRiverAreaUi(isSearchFastMode());
            double minRatio = minRiverRatioUi(isSearchFastMode());
            int area = Integer.parseInt(searchMinRiverAreaField.getText().trim());
            area = Math.max(minArea, Math.min(MAX_RIVER_AREA_UI, area));
            double full = currentFullArea(searchYMinField, searchYMaxField);
            searchRiverParamUpdating = true;
            double ratio = full > 0 ? (area / full * 100.0) : 0;
            ratio = Math.max(minRatio, Math.min(MAX_RIVER_RATIO_UI, ratio));
            searchMinRiverRatioField.setText(String.format("%.2f", ratio));
            searchMinRiverAreaField.setText(String.valueOf(area));
        } catch (NumberFormatException ignored) {
        } finally {
            searchRiverParamUpdating = false;
        }
    }

    /**
     * 单种子 Tab：根据占比同步面积（仅 Tab 内联动）
     */
    private void syncSearchAreaFromRatio() {
        if (searchRiverParamUpdating || searchMinRiverAreaField == null || searchMinRiverRatioField == null) return;
        try {
            int minArea = minRiverAreaUi(isSearchFastMode());
            double minRatio = minRiverRatioUi(isSearchFastMode());
            double ratio = Double.parseDouble(searchMinRiverRatioField.getText().trim());
            ratio = Math.max(minRatio, Math.min(MAX_RIVER_RATIO_UI, ratio));
            double full = currentFullArea(searchYMinField, searchYMaxField);
            searchRiverParamUpdating = true;
            int area = (int) Math.round(full * ratio / 100.0);
            area = Math.max(minArea, Math.min(MAX_RIVER_AREA_UI, area));
            searchMinRiverAreaField.setText(String.valueOf(area));
            searchMinRiverRatioField.setText(String.format("%.2f", ratio));
        } catch (NumberFormatException ignored) {
        } finally {
            searchRiverParamUpdating = false;
        }
    }

    /**
     * 列表 Tab：根据面积同步占比
     */
    private void syncListRatioFromArea() {
        if (listRiverParamUpdating || listMinRiverAreaField == null || listMinRiverRatioField == null) return;
        try {
            int minArea = minRiverAreaUi(isListFastMode());
            double minRatio = minRiverRatioUi(isListFastMode());
            int area = Integer.parseInt(listMinRiverAreaField.getText().trim());
            area = Math.max(minArea, Math.min(MAX_RIVER_AREA_UI, area));
            double full = currentFullArea(listYMinField, listYMaxField);
            listRiverParamUpdating = true;
            double ratio = full > 0 ? (area / full * 100.0) : 0;
            ratio = Math.max(minRatio, Math.min(MAX_RIVER_RATIO_UI, ratio));
            listMinRiverRatioField.setText(String.format("%.2f", ratio));
            listMinRiverAreaField.setText(String.valueOf(area));
        } catch (NumberFormatException ignored) {
        } finally {
            listRiverParamUpdating = false;
        }
    }

    /**
     * 列表 Tab：根据占比同步面积
     */
    private void syncListAreaFromRatio() {
        if (listRiverParamUpdating || listMinRiverAreaField == null || listMinRiverRatioField == null) return;
        try {
            int minArea = minRiverAreaUi(isListFastMode());
            double minRatio = minRiverRatioUi(isListFastMode());
            double ratio = Double.parseDouble(listMinRiverRatioField.getText().trim());
            ratio = Math.max(minRatio, Math.min(MAX_RIVER_RATIO_UI, ratio));
            double full = currentFullArea(listYMinField, listYMaxField);
            listRiverParamUpdating = true;
            int area = (int) Math.round(full * ratio / 100.0);
            area = Math.max(minArea, Math.min(MAX_RIVER_AREA_UI, area));
            listMinRiverAreaField.setText(String.valueOf(area));
            listMinRiverRatioField.setText(String.format("%.2f", ratio));
        } catch (NumberFormatException ignored) {
        } finally {
            listRiverParamUpdating = false;
        }
    }

    /**
     * 解析最低加权总面积，无效返回 -1；有效范围取决于当前 Tab 的快速模式
     */
    private int parseMinRiverArea(JTextField field, boolean fastMode) {
        if (field == null) return -1;
        try {
            int a = Integer.parseInt(field.getText().trim());
            int minArea = minRiverAreaUi(fastMode);
            return a >= minArea && a <= MAX_RIVER_AREA_UI ? a : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** 解析河流折算系数，无效返回 -1；有效范围为 [0, 1] */
    private float parseRiverWeight(JTextField field) {
        if (field == null) return -1;
        try {
            float w = Float.parseFloat(field.getText().trim());
            if (w < 0f) return 0;
            if (w > 1.0f) return 1;
            return w;
        } catch (NumberFormatException e) {
            return DEFAULT_RIVER_WEIGHT;
        }
    }

    private void validateRiverWeightInput(JTextField field) {
        if (field == null) return;
        float w = parseRiverWeight(field);
        field.setText(String.format("%.2f", w));
    }

    // ------------------------------------------------------------------
    // 精采样层范围（B1）：yMin / yMax 输入框
    // ------------------------------------------------------------------

    /** 已校验的层范围；layers = yMax - yMin + 1。 */
    private record YRange(int yMin, int yMax) {
        int layers() {
            return yMax - yMin + 1;
        }
    }

    /**
     * 当前层范围对应的精确球壳分母：把 [yMin, yMax] 每层的 24..128 球壳格数求和后
     * 除以层数（由 native 的 {@code fullShellArea} 计算，AFK Y 取 {yMin + 23}）。
     *
     * 面积与占比的换算必须用它，而不是固定的 49659：层范围一改，满分就变。
     * 输入框暂时非法时退回默认窗口，保证联动不中断；开始搜索前仍会硬校验。
     */
    private double currentFullArea(JTextField yMinField, JTextField yMaxField) {
        int yMin = DEFAULT_Y_MIN_UI;
        int yMax = DEFAULT_Y_MAX_UI;
        try {
            if (yMinField != null) yMin = Integer.parseInt(yMinField.getText().trim());
            if (yMaxField != null) yMax = Integer.parseInt(yMaxField.getText().trim());
        } catch (NumberFormatException ignored) {
            // 输入过程中保持默认窗口，避免联动闪断
        }
        if (yMin > yMax) {
            int swap = yMin;
            yMin = yMax;
            yMax = swap;
        }
        if (yMin < Y_LIMIT_MIN_UI) yMin = Y_LIMIT_MIN_UI;
        if (yMax > Y_LIMIT_MAX_UI) yMax = Y_LIMIT_MAX_UI;
        if (yMax - yMin + 1 > MAX_Y_SPAN_UI) yMax = yMin + MAX_Y_SPAN_UI - 1;
        int full = LowYDripstoneCaveSearchRunner.fullAreaFor(
            yMin, yMax, LowYDripstoneCaveSearchRunner.defaultAfkY(yMin));
        return full > 0 ? full : RIVER_AREA_FULL;
    }

    /** 输入变化时实时标红：非法范围（非整数/倒置/越界/跨度>48）背景变红。 */
    private void attachYRangeValidation(JTextField minField, JTextField maxField) {
        attachYRangeValidation(minField, maxField, null);
    }

    /**
     * 同上，并在范围变为合法时执行 onValidChange（用于按新的满分重算占比）。
     */
    private void attachYRangeValidation(JTextField minField, JTextField maxField, Runnable onValidChange) {
        if (minField == null || maxField == null) return;
        javax.swing.event.DocumentListener listener = new javax.swing.event.DocumentListener() {
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                refreshYRangeFieldStyle(minField, maxField, onValidChange);
            }

            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                refreshYRangeFieldStyle(minField, maxField, onValidChange);
            }

            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                refreshYRangeFieldStyle(minField, maxField, onValidChange);
            }
        };
        minField.getDocument().addDocumentListener(listener);
        maxField.getDocument().addDocumentListener(listener);
        refreshYRangeFieldStyle(minField, maxField, onValidChange);
    }

    private void refreshYRangeFieldStyle(JTextField minField, JTextField maxField) {
        refreshYRangeFieldStyle(minField, maxField, null);
    }

    private void refreshYRangeFieldStyle(JTextField minField, JTextField maxField, Runnable onValidChange) {
        boolean valid = parseYRangeValues(minField, maxField) != null;
        Color ok = UIManager.getColor("TextField.background");
        if (ok == null) ok = Color.WHITE;
        Color bad = new Color(255, 205, 205);
        minField.setBackground(valid ? ok : bad);
        maxField.setBackground(valid ? ok : bad);
        if (valid && onValidChange != null) {
            onValidChange.run();
        }
    }

    /** 解析并硬校验 Y 范围，不弹窗；非法返回 null。 */
    private YRange parseYRangeValues(JTextField minField, JTextField maxField) {
        if (minField == null || maxField == null) {
            return new YRange(DEFAULT_Y_MIN_UI, DEFAULT_Y_MAX_UI);
        }
        try {
            int yMin = Integer.parseInt(minField.getText().trim());
            int yMax = Integer.parseInt(maxField.getText().trim());
            if (yMin > yMax) return null;
            if (yMin < Y_LIMIT_MIN_UI || yMax > Y_LIMIT_MAX_UI) return null;
            if (yMax - yMin + 1 > MAX_Y_SPAN_UI) return null;
            if (yMax >= Y_DROWNED_SPAWN_HARD_MAX) return null;
            return new YRange(yMin, yMax);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * 点击“开始搜索”后、进入 native 前调用：硬校验失败直接报错返回 null；
     * 通过后弹出两条不阻断流程的软警告。
     */
    private YRange readAndValidateYRange(JTextField minField, JTextField maxField) {
        if (minField == null || maxField == null) {
            return new YRange(DEFAULT_Y_MIN_UI, DEFAULT_Y_MAX_UI);
        }
        int yMin;
        int yMax;
        try {
            yMin = Integer.parseInt(minField.getText().trim());
            yMax = Integer.parseInt(maxField.getText().trim());
        } catch (NumberFormatException e) {
            JOptionPane.showMessageDialog(this, getString("error.yRangeInteger"),
                    getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
            return null;
        }
        if (yMin > yMax) {
            JOptionPane.showMessageDialog(this, getString("error.yMinGreaterThanYMax"),
                    getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
            return null;
        }
        if (yMin < Y_LIMIT_MIN_UI || yMax > Y_LIMIT_MAX_UI) {
            JOptionPane.showMessageDialog(this,
                    getString("error.yRangeOutOfBounds", Y_LIMIT_MIN_UI, Y_LIMIT_MAX_UI, yMin, yMax),
                    getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
            return null;
        }
        final int layers = yMax - yMin + 1;
        if (layers > MAX_Y_SPAN_UI) {
            JOptionPane.showMessageDialog(this,
                    getString("error.ySpanTooLarge", layers, MAX_Y_SPAN_UI),
                    getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
            return null;
        }
        if (yMax >= Y_DROWNED_SPAWN_HARD_MAX) {
            JOptionPane.showMessageDialog(this,
                    getString("error.yMaxTooHighForDrowned"),
                    getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
            return null;
        }
        showYRangeSoftWarnings(yMin, yMax);
        return new YRange(yMin, yMax);
    }

    /** 软警告：不阻断流程，单按钮“继续”。 */
    private void showYRangeSoftWarnings(int yMin, int yMax) {
        Object[] options = {getString("button.resume")};
        if (yMax - yMin + 1 > Y_SOFT_SPAN_UI) {
            JOptionPane.showOptionDialog(this,
                    getString("dialog.yRange.wide", yMax - yMin + 1),
                    getString("prompt.warning"), JOptionPane.DEFAULT_OPTION,
                    JOptionPane.WARNING_MESSAGE, null, options, options[0]);
        }
        if (yMin > Y_SOFT_MIN_UI) {
            JOptionPane.showOptionDialog(this,
                    getString("dialog.yRange.lowMin", yMin),
                    getString("prompt.warning"), JOptionPane.DEFAULT_OPTION,
                    JOptionPane.WARNING_MESSAGE, null, options, options[0]);
        }
    }

    private void setYRangeFieldsEnabled(boolean enabled, boolean listTab) {
        if (listTab) {
            if (listYMinField != null) listYMinField.setEnabled(enabled);
            if (listYMaxField != null) listYMaxField.setEnabled(enabled);
        } else {
            if (searchYMinField != null) searchYMinField.setEnabled(enabled);
            if (searchYMaxField != null) searchYMaxField.setEnabled(enabled);
        }
    }

    /** 结果导出的模型标识（层数变化后结果不可比，导出必须带）。 */
    private String modelTag(boolean listTab) {
        int yMin = listTab ? lastListSearchYMin : lastSearchYMin;
        int yMax = listTab ? lastListSearchYMax : lastSearchYMax;
        return LowYDripstoneCaveSearchRunner.modelId(yMin, yMax);
    }

    // 排序搜索结果（按加权总面积 total 从大到小；行格式含 s= total cave= river=）

    /**
     * 从结果行解析加权总面积 total，格式 /tp x -39 z s=total/49659 = pct% cave=N river=M
     */
    private int parseAreaFromResultLine(String line) {
        int sIdx = line.indexOf("s=");
        if (sIdx < 0) return -1;
        int slashIdx = line.indexOf("/", sIdx + 2);
        if (slashIdx < 0) return -1;
        try {
            return Integer.parseInt(line.substring(sIdx + 2, slashIdx).trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private void sortSearchResults() {
        String text = searchResultArea.getText().trim();
        if (text.isEmpty()) return;
        String[] lines = text.split("\n");
        List<String> withArea = new ArrayList<>();
        List<String> other = new ArrayList<>();
        for (String line : lines) {
            line = line.trim();
            if (line.isEmpty()) continue;
            int area = parseAreaFromResultLine(line);
            if (area >= 0) {
                withArea.add(line);
            } else {
                other.add(line);
            }
        }
        withArea.sort((a, b) -> {
            int areaA = parseAreaFromResultLine(a);
            int areaB = parseAreaFromResultLine(b);
            return Integer.compare(areaB, areaA);
        });
        StringBuilder sb = new StringBuilder();
        for (String s : withArea) sb.append(s).append("\n");
        for (String s : other) sb.append(s).append("\n");
        searchResultArea.setText(sb.toString());
    }

    private String buildPitCreditHtml() {
        StringBuilder sb = new StringBuilder();
        sb.append(getString("hint.fullMapPitRatio")).append("<br>");
        sb.append(getString("hint.outputHint"));
        return sb.toString();
    }

    private JPanel createFullMapPitSearchPanel() {
        JPanel mainPanel = new JPanel(new BorderLayout());
        mainPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        JPanel leftPanel = new JPanel(new BorderLayout());
        JPanel inputPanel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.anchor = GridBagConstraints.WEST;

        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        pitSeedLabel = new JLabel(getString("label.seed"));
        pitSeedLabel.setFont(getLoadedFont());
        inputPanel.add(pitSeedLabel, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        pitSeedField = new JTextField(20);
        pitSeedField.setFont(getLoadedFont());
        pitSeedField.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusLost(java.awt.event.FocusEvent e) {
                validateIntegerInput(pitSeedField, getString("label.seed").replace(":", ""));
            }
        });
        inputPanel.add(pitSeedField, gbc);

        gbc.gridx = 0;
        gbc.gridy = 1;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        pitThreadCountLabel = new JLabel(getString("label.threadCount"));
        pitThreadCountLabel.setFont(getLoadedFont());
        inputPanel.add(pitThreadCountLabel, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        pitThreadCountField = new JTextField(String.valueOf(Runtime.getRuntime().availableProcessors()), 20);
        pitThreadCountField.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusLost(java.awt.event.FocusEvent e) {
                validateIntegerInput(pitThreadCountField, getString("label.threadCount").replace(":", ""));
            }
        });
        inputPanel.add(pitThreadCountField, gbc);

        gbc.gridx = 0;
        gbc.gridy = 2;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        pitMinRiverAreaLabel = new JLabel(getString("label.minRiverArea"));
        pitMinRiverAreaLabel.setFont(getLoadedFont());
        inputPanel.add(pitMinRiverAreaLabel, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        pitMinRiverAreaField = new JTextField(String.valueOf(DEFAULT_PIT_AREA_UI), 20);
        pitMinRiverAreaField.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusLost(java.awt.event.FocusEvent e) {
                syncPitRatioFromArea();
            }
        });
        inputPanel.add(pitMinRiverAreaField, gbc);

        gbc.gridx = 0;
        gbc.gridy = 3;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        pitMinRiverRatioLabel = new JLabel(getString("label.minRiverRatio"));
        pitMinRiverRatioLabel.setFont(getLoadedFont());
        inputPanel.add(pitMinRiverRatioLabel, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        pitMinRiverRatioField = new JTextField(String.format("%.2f", DEFAULT_PIT_RATIO_UI), 20);
        pitMinRiverRatioField.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusLost(java.awt.event.FocusEvent e) {
                syncPitAreaFromRatio();
            }
        });
        inputPanel.add(pitMinRiverRatioField, gbc);

        // 精采样 Y 范围上限（B1；与大坑精算共用的体积积分层范围）
        gbc.gridx = 0;
        gbc.gridy = 4;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        pitYMaxLabel = new JLabel(getString("label.yMax"));
        pitYMaxLabel.setFont(getLoadedFont());
        inputPanel.add(pitYMaxLabel, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        pitYMaxField = new JTextField(String.valueOf(DEFAULT_Y_MAX_UI), 20);
        pitYMaxField.setToolTipText(getString("hint.yRange"));
        inputPanel.add(pitYMaxField, gbc);

        // 精采样 Y 范围下限（B1）
        gbc.gridx = 0;
        gbc.gridy = 5;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        pitYMinLabel = new JLabel(getString("label.yMin"));
        pitYMinLabel.setFont(getLoadedFont());
        inputPanel.add(pitYMinLabel, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        pitYMinField = new JTextField(String.valueOf(DEFAULT_Y_MIN_UI), 20);
        pitYMinField.setToolTipText(getString("hint.yRange"));
        inputPanel.add(pitYMinField, gbc);
        attachYRangeValidation(pitYMinField, pitYMaxField, this::syncPitRatioFromArea);

        addPitBoundRow(inputPanel, gbc, 6, "label.minX", BOUNDARY_MIN_X);
        addPitBoundRow(inputPanel, gbc, 7, "label.maxX", BOUNDARY_MAX_X);
        addPitBoundRow(inputPanel, gbc, 8, "label.minZ", BOUNDARY_MIN_Z);
        addPitBoundRow(inputPanel, gbc, 9, "label.maxZ", BOUNDARY_MAX_Z);

        gbc.gridx = 0;
        gbc.gridy = 10;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        pitSquareSideCheckBox = new JCheckBox(getString("label.squareSide"));
        pitSquareSideCheckBox.setFont(getLoadedFont());
        inputPanel.add(pitSquareSideCheckBox, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        long pitDefaultSide = (long) BOUNDARY_MAX_X - BOUNDARY_MIN_X + 1;
        pitSquareSideField = new JTextField(String.valueOf(pitDefaultSide), 20);
        pitSquareSideCheckBox.setSelected(true);
        pitSquareSideCheckBox.addActionListener(e -> onPitSquareSideModeToggled());
        pitSquareSideField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                applyPitSquareSideToBounds();
            }

            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                applyPitSquareSideToBounds();
            }

            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                applyPitSquareSideToBounds();
            }
        });
        pitSquareSideField.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusLost(java.awt.event.FocusEvent e) {
                validateIntegerInput(pitSquareSideField, getString("label.squareSide").replace(":", ""));
            }
        });
        inputPanel.add(pitSquareSideField, gbc);
        applyPitBoundFieldEnableState(true);
        applyPitSquareSideToBounds();

        gbc.gridx = 0;
        gbc.gridy = 11;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        pitMcVersionLabel = new JLabel(getString("label.mcVersion"));
        pitMcVersionLabel.setFont(getLoadedFont());
        inputPanel.add(pitMcVersionLabel, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        pitMcVersionComboBox = new JComboBox<>(SUPPORTED_MC_VERSIONS);
        pitMcVersionComboBox.setSelectedItem(DEFAULT_MC_VERSION);
        pitMcVersionComboBox.setFont(getLoadedFont());
        inputPanel.add(pitMcVersionComboBox, gbc);

        gbc.gridx = 0;
        gbc.gridy = 12;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        pitLanguageLabel = new JLabel(getString("label.language"));
        pitLanguageLabel.setFont(getLoadedFont());
        inputPanel.add(pitLanguageLabel, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        pitLanguageComboBox = new JComboBox<>(new String[]{"中文", "English"});
        pitLanguageComboBox.setSelectedIndex(currentLocale.getLanguage().equals("zh") ? 0 : 1);
        pitLanguageComboBox.addActionListener(e -> {
            if (pitLanguageUpdating || languageComboBox == null || pitLanguageComboBox == null) {
                return;
            }
            int idx = pitLanguageComboBox.getSelectedIndex();
            if (idx >= 0 && languageComboBox.getSelectedIndex() != idx) {
                languageComboBox.setSelectedIndex(idx);
            }
        });
        inputPanel.add(pitLanguageComboBox, gbc);

        JPanel buttonPanel = new JPanel(new FlowLayout());
        pitStartButton = new JButton(getString("button.startSearch"));
        pitPauseButton = new JButton(getString("button.pause"));
        pitStopButton = new JButton(getString("button.stop"));
        pitResetButton = new JButton(getString("button.reset"));
        pitResetCoordinatesButton = new JButton(getString("button.resetToWorldBorder"));
        pitPauseButton.setEnabled(false);
        pitStopButton.setEnabled(false);
        buttonPanel.add(pitStartButton);
        buttonPanel.add(pitPauseButton);
        buttonPanel.add(pitStopButton);
        buttonPanel.add(pitResetButton);
        buttonPanel.add(pitResetCoordinatesButton);

        JPanel creditPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
        creditPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        pitCreditLabel = new JLabel(getString("credit.text", buildPitCreditHtml()));
        pitCreditLabel.setFont(getLoadedFont());
        creditPanel.add(pitCreditLabel);

        JPanel creditButtonPanel = new JPanel(new BorderLayout());
        creditButtonPanel.add(creditPanel, BorderLayout.NORTH);
        creditButtonPanel.add(buttonPanel, BorderLayout.SOUTH);

        JPanel progressPanel = new JPanel(new GridBagLayout());
        GridBagConstraints pgc = new GridBagConstraints();
        pgc.insets = new Insets(5, 5, 5, 5);
        pgc.anchor = GridBagConstraints.WEST;
        pgc.fill = GridBagConstraints.HORIZONTAL;
        pgc.weightx = 1.0;
        pgc.gridx = 0;
        pgc.gridy = 0;
        pgc.gridwidth = 2;
        pitProgressBar = new JProgressBar(0, 100);
        pitProgressBar.setStringPainted(true);
        pitProgressBar.setString(getString("progress.format", 0, 0, 0.0));
        progressPanel.add(pitProgressBar, pgc);
        pgc.gridwidth = 1;
        pgc.gridy = 1;
        pitElapsedTimeLabel = new JLabel(getString("elapsedTime", formatTime(0)));
        progressPanel.add(pitElapsedTimeLabel, pgc);
        pgc.gridy = 3;
        pitRemainingTimeLabel = new JLabel(getString("remainingTime.calculating"));
        progressPanel.add(pitRemainingTimeLabel, pgc);

        leftPanel.add(inputPanel, BorderLayout.NORTH);
        leftPanel.add(creditButtonPanel, BorderLayout.CENTER);
        JPanel leftBottomPanel = new JPanel(new BorderLayout());
        leftBottomPanel.add(progressPanel, BorderLayout.NORTH);
        JPanel leftContainer = new JPanel(new BorderLayout());
        leftContainer.add(leftPanel, BorderLayout.CENTER);
        leftContainer.add(leftBottomPanel, BorderLayout.SOUTH);

        pitRightPanel = new JPanel(new BorderLayout());
        pitRightPanel.setBorder(BorderFactory.createTitledBorder(getString("result.pitBorder")));
        pitResultArea = new JTextArea();
        pitResultArea.setEditable(false);
        pitResultArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        JScrollPane scrollPane = new JScrollPane(pitResultArea);
        scrollPane.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_ALWAYS);
        JPanel exportSortPanel = new JPanel(new FlowLayout());
        pitExportButton = new JButton(getString("button.export"));
        pitExportButton.addActionListener(e -> exportPitResults());
        pitSortButton = new JButton(getString("button.sort"));
        pitSortButton.addActionListener(e -> sortPitResults());
        exportSortPanel.add(pitExportButton);
        exportSortPanel.add(pitSortButton);
        pitRightPanel.add(scrollPane, BorderLayout.CENTER);
        pitRightPanel.add(exportSortPanel, BorderLayout.SOUTH);

        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, leftContainer, pitRightPanel);
        splitPane.setDividerLocation(600);
        splitPane.setResizeWeight(0.5);
        mainPanel.add(splitPane, BorderLayout.CENTER);

        pitStartButton.addActionListener(e -> startPitSearch());
        pitPauseButton.addActionListener(e -> togglePitPause());
        pitStopButton.addActionListener(e -> stopPitSearch());
        pitResetButton.addActionListener(e -> resetPitDefaults());
        pitResetCoordinatesButton.addActionListener(e -> resetPitCoordinatesToWorldBorder());
        return mainPanel;
    }

    private void addPitBoundRow(JPanel inputPanel, GridBagConstraints gbc, int row, String labelKey, int initial) {
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        JLabel label = new JLabel(getString(labelKey));
        label.setFont(getLoadedFont());
        inputPanel.add(label, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        JTextField field = new JTextField(String.valueOf(initial), 20);
        field.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusLost(java.awt.event.FocusEvent e) {
                validateIntegerInput(field, getString(labelKey).replace(":", ""));
            }
        });
        inputPanel.add(field, gbc);
        if ("label.minX".equals(labelKey)) {
            pitMinXLabel = label;
            pitMinXField = field;
        } else if ("label.maxX".equals(labelKey)) {
            pitMaxXLabel = label;
            pitMaxXField = field;
        } else if ("label.minZ".equals(labelKey)) {
            pitMinZLabel = label;
            pitMinZField = field;
        } else {
            pitMaxZLabel = label;
            pitMaxZField = field;
        }
    }

    private void syncPitRatioFromArea() {
        if (pitRiverParamUpdating || pitMinRiverAreaField == null || pitMinRiverRatioField == null) return;
        try {
            int area = Integer.parseInt(pitMinRiverAreaField.getText().trim());
            area = Math.max(MIN_PIT_AREA_UI, Math.min(MAX_RIVER_AREA_UI, area));
            double full = currentFullArea(pitYMinField, pitYMaxField);
            double ratio = full > 0 ? (area / full * 100.0) : 0;
            ratio = Math.max(MIN_PIT_RATIO_UI, Math.min(MAX_RIVER_RATIO_UI, ratio));
            pitRiverParamUpdating = true;
            pitMinRiverRatioField.setText(String.format("%.2f", ratio));
            pitMinRiverAreaField.setText(String.valueOf(area));
        } catch (NumberFormatException ignored) {
        } finally {
            pitRiverParamUpdating = false;
        }
    }

    private void syncPitAreaFromRatio() {
        if (pitRiverParamUpdating || pitMinRiverAreaField == null || pitMinRiverRatioField == null) return;
        try {
            double ratio = Double.parseDouble(pitMinRiverRatioField.getText().trim());
            ratio = Math.max(MIN_PIT_RATIO_UI, Math.min(MAX_RIVER_RATIO_UI, ratio));
            double full = currentFullArea(pitYMinField, pitYMaxField);
            int area = (int) Math.round(full * ratio / 100.0);
            area = Math.max(MIN_PIT_AREA_UI, Math.min(MAX_RIVER_AREA_UI, area));
            pitRiverParamUpdating = true;
            pitMinRiverAreaField.setText(String.valueOf(area));
            pitMinRiverRatioField.setText(String.format("%.2f", ratio));
        } catch (NumberFormatException ignored) {
        } finally {
            pitRiverParamUpdating = false;
        }
    }

    private Integer parsePitBound(JTextField field, String integerKey, String formatKey, int resetValue) {
        if (field == null) {
            return resetValue;
        }
        try {
            double value = Double.parseDouble(field.getText().trim());
            if (value != Math.floor(value) || value < Integer.MIN_VALUE || value > Integer.MAX_VALUE) {
                JOptionPane.showMessageDialog(this, getString(integerKey), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                field.setText(String.valueOf(resetValue));
                return null;
            }
            return (int) value;
        } catch (NumberFormatException e) {
            JOptionPane.showMessageDialog(this, getString(formatKey), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
            field.setText(String.valueOf(resetValue));
            return null;
        }
    }

    /** 0 = switch to fast search, 1 = stay and search, -1 = dismissed. */
    private int askFastSearch() {
        Object[] options = {getString("dialog.fastSearch.try"), getString("dialog.fastSearch.stay")};
        return JOptionPane.showOptionDialog(this, getString("dialog.fastSearch.message"), getString("prompt.information"),
                JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, options, options[0]);
    }

    /** 0 = start fast search anyway, 1 = go back to the first tab, -1 = dismissed. */
    private int askUnlikelyFastSearch() {
        Object[] options = {getString("dialog.fastSearch.insist"), getString("dialog.fastSearch.back")};
        return JOptionPane.showOptionDialog(this, getString("dialog.fastSearch.unlikely"), getString("prompt.warning"),
                JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null, options, options[1]);
    }

    private void openFastSearchWithSingleSeedInputs(long seed, int threadCount, int minX, int maxX, int minZ, int maxZ) {
        if (pitSeedField != null) {
            pitSeedField.setText(Long.toString(seed));
        }
        if (pitThreadCountField != null) {
            pitThreadCountField.setText(String.valueOf(threadCount));
        }
        if (pitMcVersionComboBox != null && searchMcVersionComboBox != null) {
            pitMcVersionComboBox.setSelectedIndex(searchMcVersionComboBox.getSelectedIndex());
        }
        boolean square = squareSideCheckBox != null && squareSideCheckBox.isSelected();
        pitSquareSideUpdating = true;
        try {
            if (pitSquareSideCheckBox != null) {
                pitSquareSideCheckBox.setSelected(square);
            }
            if (square && pitSquareSideField != null && squareSideField != null) {
                pitSquareSideField.setText(squareSideField.getText().trim());
            }
        } finally {
            pitSquareSideUpdating = false;
        }
        if (square) {
            applyPitSquareSideToBounds();
        } else {
            if (pitMinXField != null) pitMinXField.setText(String.valueOf(minX));
            if (pitMaxXField != null) pitMaxXField.setText(String.valueOf(maxX));
            if (pitMinZField != null) pitMinZField.setText(String.valueOf(minZ));
            if (pitMaxZField != null) pitMaxZField.setText(String.valueOf(maxZ));
        }
        applyPitBoundFieldEnableState(true);
        if (pitMinRiverAreaField != null) {
            pitMinRiverAreaField.setText(String.valueOf(DEFAULT_PIT_AREA_UI));
        }
        if (pitMinRiverRatioField != null) {
            pitMinRiverRatioField.setText(String.format("%.2f", DEFAULT_PIT_RATIO_UI));
        }
        // 精采样 Y 范围跟着跳转，避免大坑页悄悄换回默认窗口
        if (pitYMinField != null && searchYMinField != null) {
            pitYMinField.setText(searchYMinField.getText().trim());
        }
        if (pitYMaxField != null && searchYMaxField != null) {
            pitYMaxField.setText(searchYMaxField.getText().trim());
        }
        if (tabbedPane != null && tabbedPane.getTabCount() > 2) {
            tabbedPane.setSelectedIndex(2);
        }
    }

    /** Copy the fast-search inputs back to the first tab. River weight and fast mode stay as they are. */
    private void openSingleSeedWithFastSearchInputs(long seed, int threadCount, int minX, int maxX, int minZ, int maxZ) {
        if (searchSeedField != null) {
            searchSeedField.setText(Long.toString(seed));
        }
        if (searchThreadCountField != null) {
            searchThreadCountField.setText(String.valueOf(threadCount));
        }
        if (searchMcVersionComboBox != null && pitMcVersionComboBox != null) {
            searchMcVersionComboBox.setSelectedIndex(pitMcVersionComboBox.getSelectedIndex());
        }
        boolean square = pitSquareSideCheckBox != null && pitSquareSideCheckBox.isSelected();
        squareSideUpdating = true;
        try {
            if (squareSideCheckBox != null) {
                squareSideCheckBox.setSelected(square);
            }
            if (square && squareSideField != null && pitSquareSideField != null) {
                squareSideField.setText(pitSquareSideField.getText().trim());
            }
        } finally {
            squareSideUpdating = false;
        }
        if (square) {
            applySquareSideToBounds();
        } else {
            if (minXField != null) minXField.setText(String.valueOf(minX));
            if (maxXField != null) maxXField.setText(String.valueOf(maxX));
            if (minZField != null) minZField.setText(String.valueOf(minZ));
            if (maxZField != null) maxZField.setText(String.valueOf(maxZ));
        }
        applyBoundFieldEnableState(!isSearchRunning);
        if (searchMinRiverAreaField != null && pitMinRiverAreaField != null) {
            searchRiverParamUpdating = true;
            try {
                searchMinRiverAreaField.setText(pitMinRiverAreaField.getText().trim());
                if (searchMinRiverRatioField != null && pitMinRiverRatioField != null) {
                    searchMinRiverRatioField.setText(pitMinRiverRatioField.getText().trim());
                }
            } finally {
                searchRiverParamUpdating = false;
            }
        }
        if (searchRiverWeightField != null && searchRiverWeightField.getText().trim().isEmpty()) {
            searchRiverWeightField.setText(String.format("%.2f", DEFAULT_RIVER_WEIGHT_UI));
        }
        if (searchYMinField != null && pitYMinField != null) {
            searchYMinField.setText(pitYMinField.getText().trim());
        }
        if (searchYMaxField != null && pitYMaxField != null) {
            searchYMaxField.setText(pitYMaxField.getText().trim());
        }
        if (tabbedPane != null) {
            tabbedPane.setSelectedIndex(0);
        }
    }

    private int parsePitMinArea() {
        if (pitMinRiverAreaField == null) return -1;
        try {
            int a = Integer.parseInt(pitMinRiverAreaField.getText().trim());
            return a >= MIN_PIT_AREA_UI && a <= MAX_RIVER_AREA_UI ? a : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private void resetPitDefaults() {
        if (pitMinRiverAreaField != null) {
            pitMinRiverAreaField.setText(String.valueOf(DEFAULT_PIT_AREA_UI));
        }
        if (pitMinRiverRatioField != null) {
            pitMinRiverRatioField.setText(String.format("%.2f", DEFAULT_PIT_RATIO_UI));
        }
        if (pitYMinField != null) {
            pitYMinField.setText(String.valueOf(DEFAULT_Y_MIN_UI));
        }
        if (pitYMaxField != null) {
            pitYMaxField.setText(String.valueOf(DEFAULT_Y_MAX_UI));
        }
        resetPitCoordinatesToWorldBorder();
        if (pitResultArea != null) {
            pitResultArea.setText("");
        }
    }

    private void resetPitCoordinatesToWorldBorder() {
        long side = (long) BOUNDARY_MAX_X - BOUNDARY_MIN_X + 1;
        pitSquareSideUpdating = true;
        try {
            if (pitSquareSideCheckBox != null) {
                pitSquareSideCheckBox.setSelected(true);
            }
            if (pitSquareSideField != null) {
                pitSquareSideField.setText(String.valueOf(side));
            }
        } finally {
            pitSquareSideUpdating = false;
        }
        applyPitSquareSideToBounds();
        applyPitBoundFieldEnableState(!isPitSearchRunning);
    }

    private void onPitSquareSideModeToggled() {
        applyPitBoundFieldEnableState(!isPitSearchRunning);
        if (pitSquareSideCheckBox != null && pitSquareSideCheckBox.isSelected()) {
            applyPitSquareSideToBounds();
        }
    }

    private void applyPitBoundFieldEnableState(boolean allowEdit) {
        boolean squareMode = pitSquareSideCheckBox != null && pitSquareSideCheckBox.isSelected();
        if (pitSquareSideCheckBox != null) {
            pitSquareSideCheckBox.setEnabled(allowEdit);
        }
        if (pitSquareSideField != null) {
            pitSquareSideField.setEnabled(allowEdit && squareMode);
        }
        boolean boundsEditable = allowEdit && !squareMode;
        if (pitMinXField != null) pitMinXField.setEnabled(boundsEditable);
        if (pitMaxXField != null) pitMaxXField.setEnabled(boundsEditable);
        if (pitMinZField != null) pitMinZField.setEnabled(boundsEditable);
        if (pitMaxZField != null) pitMaxZField.setEnabled(boundsEditable);
    }

    /** Fill the fast-search min/max from the square side, centered at (0, 0). */
    private void applyPitSquareSideToBounds() {
        if (pitSquareSideUpdating || pitSquareSideCheckBox == null || !pitSquareSideCheckBox.isSelected()) {
            return;
        }
        if (pitSquareSideField == null || pitMinXField == null) {
            return;
        }
        String text = pitSquareSideField.getText().trim();
        if (text.isEmpty()) {
            return;
        }
        try {
            long side = Long.parseLong(text);
            if (side < 1) {
                return;
            }
            long min = -side / 2;
            long max = min + side - 1;
            if (min < Integer.MIN_VALUE || max > Integer.MAX_VALUE) {
                return;
            }
            pitSquareSideUpdating = true;
            pitMinXField.setText(String.valueOf((int) min));
            pitMaxXField.setText(String.valueOf((int) max));
            pitMinZField.setText(String.valueOf((int) min));
            pitMaxZField.setText(String.valueOf((int) max));
            pitSquareSideUpdating = false;
        } catch (NumberFormatException ignored) {
        }
    }

    private void startPitSearch() {
        if (isPitSearchRunning && isPitSearchPaused) {
            if (pitSearchRunner != null) {
                pitSearchRunner.resume();
                isPitSearchPaused = false;
                pitPauseButton.setText(getString("button.pause"));
            }
            return;
        }
        if (LowYDripstoneCaveSearchRunner.isAnySearchActive()) {
            JOptionPane.showMessageDialog(this, getString("error.searchBusy"), getString("prompt.error"), JOptionPane.WARNING_MESSAGE);
            return;
        }
        try {
            String seedText = pitSeedField.getText().trim();
            if (seedText.isEmpty()) {
                JOptionPane.showMessageDialog(this, getString("error.seedRequired"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                return;
            }
            long seed;
            try {
                double seedDouble = Double.parseDouble(seedText);
                if (seedDouble != Math.floor(seedDouble)) {
                    JOptionPane.showMessageDialog(this, getString("error.seedMustBeInteger"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                    return;
                }
                seed = Long.parseLong(seedText);
            } catch (NumberFormatException e) {
                JOptionPane.showMessageDialog(this, getString("error.seedFormatError"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                return;
            }

            int threadCount;
            try {
                double threadDouble = Double.parseDouble(pitThreadCountField.getText().trim());
                if (threadDouble != Math.floor(threadDouble)) {
                    JOptionPane.showMessageDialog(this, getString("error.threadCountMustBeInteger"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                    return;
                }
                threadCount = (int) threadDouble;
            } catch (NumberFormatException e) {
                JOptionPane.showMessageDialog(this, getString("error.threadCountFormatError"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                return;
            }
            if (threadCount < 1) {
                JOptionPane.showMessageDialog(this, getString("error.threadCountRequired"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                return;
            }
            int cpuThreads = Runtime.getRuntime().availableProcessors();
            if (threadCount > cpuThreads) {
                int result = JOptionPane.showConfirmDialog(this,
                        getString("error.threadCountExceedsCPU", cpuThreads, cpuThreads),
                        getString("prompt.adjustThreadCount"),
                        JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
                if (result == JOptionPane.YES_OPTION) {
                    threadCount = cpuThreads;
                    pitThreadCountField.setText(String.valueOf(cpuThreads));
                } else {
                    return;
                }
            }

            int minArea = parsePitMinArea();
            if (minArea < 0) {
                JOptionPane.showMessageDialog(this, getString("error.minRiverAreaInvalid"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                return;
            }
            // 大坑精算同样按配置的 Y 范围做体积积分
            YRange yRange = readAndValidateYRange(pitYMinField, pitYMaxField);
            if (yRange == null) {
                return;
            }
            Integer minX = parsePitBound(pitMinXField, "error.minXMustBeInteger", "error.minXFormatError", BOUNDARY_MIN_X);
            Integer maxX = parsePitBound(pitMaxXField, "error.maxXMustBeInteger", "error.maxXFormatError", BOUNDARY_MAX_X);
            Integer minZ = parsePitBound(pitMinZField, "error.minZMustBeInteger", "error.minZFormatError", BOUNDARY_MIN_Z);
            Integer maxZ = parsePitBound(pitMaxZField, "error.maxZMustBeInteger", "error.maxZFormatError", BOUNDARY_MAX_Z);
            if (minX == null || maxX == null || minZ == null || maxZ == null) {
                return;
            }
            if (minX >= maxX) {
                JOptionPane.showMessageDialog(this, getString("error.minXGreaterThanMaxX"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                return;
            }
            if (minZ >= maxZ) {
                JOptionPane.showMessageDialog(this, getString("error.minZGreaterThanMaxZ"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                return;
            }
            long searchArea = (long) maxX - minX + 1L;
            searchArea *= (long) maxZ - minZ + 1L;
            if (searchArea > LowYDripstoneCaveSearchRunner.MAX_SEARCH_AREA_BLOCKS) {
                JOptionPane.showMessageDialog(this, getString("error.searchAreaTooLarge"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                return;
            }
            boolean outOfBounds = minX < BOUNDARY_MIN_X || maxX > BOUNDARY_MAX_X || minZ < BOUNDARY_MIN_Z || maxZ > BOUNDARY_MAX_Z;
            if (outOfBounds) {
                int result = JOptionPane.showConfirmDialog(this, getString("error.outOfBounds"), getString("prompt.warning"),
                        JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
                if (result != JOptionPane.YES_OPTION) {
                    return;
                }
            }
            if (WeirdnessYOffset.score(seed) > WeirdnessYOffset.LUCKY_LOW_PROB_BELOW) {
                int choice = askUnlikelyFastSearch();
                if (choice == 1) {
                    openSingleSeedWithFastSearchInputs(seed, threadCount, minX, maxX, minZ, maxZ);
                    return;
                }
                if (choice != 0) {
                    return;
                }
            }
            isPitSearchRunning = true;
            isPitSearchPaused = false;
            lastPitYMin = yRange.yMin();
            lastPitYMax = yRange.yMax();
            setPitControlsEnabled(false);
            pitPauseButton.setEnabled(true);
            pitPauseButton.setText(getString("button.pause"));
            pitStopButton.setEnabled(true);
            final long resultToken = pitSearchResultToken.incrementAndGet();
            pitResultArea.setText("");
            pitProgressBar.setIndeterminate(true);
            pitProgressBar.setValue(0);
            pitProgressBar.setString(getString("remainingTime.calculating"));
            pitElapsedTimeLabel.setText(getString("elapsedTime", formatTime(0)));
            pitRemainingTimeLabel.setText(getString("remainingTime.calculating"));

            pitSearchRunner = new LowYDripstoneCaveSearchRunner();
            if (!pitSearchRunner.startRiverSearch(seed, minX, maxX, minZ, maxZ,
                    minArea, 0f,
                    yRange.yMin(),
                    yRange.yMax(),
                    threadCount, false, selectedMcVersion(pitMcVersionComboBox),
                    LowYDripstoneCaveSearchRunner.SEARCH_MODE_FULL_MAP_PIT, false,
                    info -> updatePitSearchProgress(resultToken, info),
                    line -> addPitResult(resultToken, line))) {
                isPitSearchRunning = false;
                setPitControlsEnabled(true);
                JOptionPane.showMessageDialog(this, getString("error.searchBusy"), getString("prompt.error"), JOptionPane.WARNING_MESSAGE);
            }
        } catch (NumberFormatException e) {
            JOptionPane.showMessageDialog(this, getString("error.invalidNumber"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
        }
    }

    private void setPitControlsEnabled(boolean enabled) {
        isPitSearchRunning = !enabled ? isPitSearchRunning : false;
        if (enabled) {
            isPitSearchPaused = false;
        }
        if (pitStartButton != null) pitStartButton.setEnabled(enabled);
        if (pitPauseButton != null) {
            pitPauseButton.setEnabled(!enabled && isPitSearchRunning);
            if (enabled) pitPauseButton.setText(getString("button.pause"));
        }
        if (pitStopButton != null) pitStopButton.setEnabled(!enabled && isPitSearchRunning);
        if (pitResetButton != null) pitResetButton.setEnabled(enabled);
        if (pitSeedField != null) pitSeedField.setEnabled(enabled);
        if (pitThreadCountField != null) pitThreadCountField.setEnabled(enabled);
        if (pitMinRiverAreaField != null) pitMinRiverAreaField.setEnabled(enabled);
        if (pitMinRiverRatioField != null) pitMinRiverRatioField.setEnabled(enabled);
        if (pitYMinField != null) pitYMinField.setEnabled(enabled);
        if (pitYMaxField != null) pitYMaxField.setEnabled(enabled);
        applyPitBoundFieldEnableState(enabled);
        if (pitResetCoordinatesButton != null) pitResetCoordinatesButton.setEnabled(enabled);
        if (pitMcVersionComboBox != null) pitMcVersionComboBox.setEnabled(enabled);
        if (pitLanguageComboBox != null) pitLanguageComboBox.setEnabled(enabled);
    }

    private void togglePitPause() {
        if (pitSearchRunner == null || !isPitSearchRunning) return;
        if (isPitSearchPaused) {
            pitSearchRunner.resume();
            isPitSearchPaused = false;
            pitPauseButton.setText(getString("button.pause"));
        } else {
            pitSearchRunner.pause();
            isPitSearchPaused = true;
            pitPauseButton.setText(getString("button.resume"));
        }
    }

    private void stopPitSearch() {
        if (pitSearchRunner != null) {
            pitSearchRunner.stop();
        }
        pitSearchResultToken.incrementAndGet();
        isPitSearchRunning = false;
        isPitSearchPaused = false;
        setPitControlsEnabled(true);
        if (pitProgressBar != null) {
            pitProgressBar.setIndeterminate(false);
        }
        if (pitRemainingTimeLabel != null) {
            pitRemainingTimeLabel.setText(getString("remainingTime.stopped"));
        }
    }

    private void updatePitSearchProgress(long resultToken, LowYDripstoneCaveSearchRunner.ProgressInfo info) {
        SwingUtilities.invokeLater(() -> {
            if (resultToken != pitSearchResultToken.get()) {
                return;
            }
            if (info.done()) {
                if (resultToken != pitSearchResultToken.get()) {
                    return;
                }
                pitSearchResultToken.incrementAndGet();
                if (!isPitSearchRunning) {
                    return;
                }
                setPitControlsEnabled(true);
                pitProgressBar.setIndeterminate(false);
                pitProgressBar.setValue(100);
                pitProgressBar.setString(getString("progress.complete", info.processed(), info.total()));
                pitRemainingTimeLabel.setText(getString("remainingTime.completed"));
                return;
            }
            if (!isPitSearchRunning) return;
            pitProgressBar.setIndeterminate(false);
            int progress = (int) Math.min(100, info.percentage());
            pitProgressBar.setValue(progress);
            int phase = info.phase();
            String stageKey = phase == 0 ? "progress.pit.stage0"
                    : phase == 2 ? "progress.pit.stage2"
                    : ((phase == 3 || phase == -1) ? "progress.pit.stage3" : "progress.pit.stage1");
            pitProgressBar.setString(getString(stageKey, info.processed(), info.total(), info.percentage()));
            pitElapsedTimeLabel.setText(getString("elapsedTime", formatTime(info.elapsedMs())));
            if (isPitSearchPaused) {
                pitRemainingTimeLabel.setText(getString("remainingTime.paused"));
                return;
            }
            if (info.phase() == -1) {
                pitRemainingTimeLabel.setText(getString("remainingTime.calculating"));
                return;
            }
            pitRemainingTimeLabel.setText(info.remainingMs() > 0
                    ? getString("remainingTime", formatTime(info.remainingMs()))
                    : getString("remainingTime.calculating"));
        });
    }

    private void addPitResult(long resultToken, String result) {
        SwingUtilities.invokeLater(() -> {
            if (resultToken != pitSearchResultToken.get()) {
                return;
            }
            if (result == null || result.isEmpty()) {
                return;
            }
            pitResultArea.append(result);
            if (!result.endsWith("\n")) {
                pitResultArea.append("\n");
            }
            pitResultArea.setCaretPosition(pitResultArea.getDocument().getLength());
        });
    }

    private void sortPitResults() {
        if (pitResultArea == null) return;
        String text = pitResultArea.getText().trim();
        if (text.isEmpty()) return;
        String[] lines = text.split("\n");
        List<String> withArea = new ArrayList<>();
        List<String> other = new ArrayList<>();
        for (String line : lines) {
            line = line.trim();
            if (line.isEmpty()) continue;
            if (parseAreaFromResultLine(line) >= 0) withArea.add(line);
            else other.add(line);
        }
        withArea.sort((a, b) -> Integer.compare(parseAreaFromResultLine(b), parseAreaFromResultLine(a)));
        StringBuilder sb = new StringBuilder();
        for (String s : withArea) sb.append(s).append("\n");
        for (String s : other) sb.append(s).append("\n");
        pitResultArea.setText(sb.toString());
    }

    private void exportPitResults() {
        String resultText = pitResultArea.getText();
        if (resultText.trim().isEmpty()) {
            JOptionPane.showMessageDialog(this, getString("error.noResultsToExport"), getString("prompt.information"), JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle(getString("dialog.exportResults"));
        fileChooser.setFileFilter(new FileNameExtensionFilter(getString("dialog.textFiles"), "txt"));
        fileChooser.setSelectedFile(new File(getString("file.searchOutput")));
        if (fileChooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            File file = fileChooser.getSelectedFile();
            try (PrintWriter writer = new PrintWriter(new FileWriter(file))) {
                writer.print("# model="
                        + LowYDripstoneCaveSearchRunner.modelId(lastPitYMin, lastPitYMax) + "\n");
                writer.print(resultText);
                JOptionPane.showMessageDialog(this, getString("success.export"), getString("prompt.success"), JOptionPane.INFORMATION_MESSAGE);
            } catch (IOException ex) {
                JOptionPane.showMessageDialog(this, getString("error.exportFailed", ex.getMessage()), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void updatePitSearchTexts() {
        if (pitSeedLabel != null) pitSeedLabel.setText(getString("label.seed"));
        if (pitThreadCountLabel != null) pitThreadCountLabel.setText(getString("label.threadCount"));
        if (pitMinRiverAreaLabel != null) pitMinRiverAreaLabel.setText(getString("label.minRiverArea"));
        if (pitMinRiverRatioLabel != null) pitMinRiverRatioLabel.setText(getString("label.minRiverRatio"));
        if (pitYMinLabel != null) pitYMinLabel.setText(getString("label.yMin"));
        if (pitYMaxLabel != null) pitYMaxLabel.setText(getString("label.yMax"));
        if (pitYMinField != null) pitYMinField.setToolTipText(getString("hint.yRange"));
        if (pitYMaxField != null) pitYMaxField.setToolTipText(getString("hint.yRange"));
        if (pitMcVersionLabel != null) pitMcVersionLabel.setText(getString("label.mcVersion"));
        if (pitMinXLabel != null) pitMinXLabel.setText(getString("label.minX"));
        if (pitMaxXLabel != null) pitMaxXLabel.setText(getString("label.maxX"));
        if (pitMinZLabel != null) pitMinZLabel.setText(getString("label.minZ"));
        if (pitMaxZLabel != null) pitMaxZLabel.setText(getString("label.maxZ"));
        if (pitSquareSideCheckBox != null) pitSquareSideCheckBox.setText(getString("label.squareSide"));
        if (pitLanguageLabel != null) pitLanguageLabel.setText(getString("label.language"));
        if (pitCreditLabel != null) {
            pitCreditLabel.setText(getString("credit.text", buildPitCreditHtml()));
        }
        if (pitRightPanel != null) {
            pitRightPanel.setBorder(BorderFactory.createTitledBorder(getString("result.pitBorder")));
        }
        if (pitStartButton != null) pitStartButton.setText(getString("button.startSearch"));
        if (pitPauseButton != null) {
            pitPauseButton.setText(getString(isPitSearchPaused ? "button.resume" : "button.pause"));
        }
        if (pitStopButton != null) pitStopButton.setText(getString("button.stop"));
        if (pitResetButton != null) pitResetButton.setText(getString("button.reset"));
        if (pitResetCoordinatesButton != null) pitResetCoordinatesButton.setText(getString("button.resetToWorldBorder"));
        if (pitExportButton != null) pitExportButton.setText(getString("button.export"));
        if (pitSortButton != null) pitSortButton.setText(getString("button.sort"));
        if (pitLanguageComboBox != null && languageComboBox != null) {
            pitLanguageUpdating = true;
            try {
                pitLanguageComboBox.setSelectedIndex(languageComboBox.getSelectedIndex());
            } finally {
                pitLanguageUpdating = false;
            }
        }
    }

    // 搜索相关方法（河流多阶段搜索）
    private void startSearch() {
        if (isSearchRunning && isSearchPaused) {
            if (searchRunner != null) {
                searchRunner.resume();
                isSearchPaused = false;
                searchPauseButton.setText(getString("button.pause"));
            }
            return;
        }
        if (LowYDripstoneCaveSearchRunner.isAnySearchActive()) {
            JOptionPane.showMessageDialog(this, getString("error.searchBusy"), getString("prompt.error"), JOptionPane.WARNING_MESSAGE);
            return;
        }

        try {
            // 验证种子
            String seedText = searchSeedField.getText().trim();
            if (seedText.isEmpty()) {
                JOptionPane.showMessageDialog(this, getString("error.seedRequired"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                return;
            }

            // 检查种子是否为整数
            double seedDouble;
            try {
                seedDouble = Double.parseDouble(seedText);
                if (seedDouble != Math.floor(seedDouble)) {
                    JOptionPane.showMessageDialog(this, getString("error.seedMustBeInteger"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                    return;
                }
            } catch (NumberFormatException e) {
                JOptionPane.showMessageDialog(this, getString("error.seedFormatError"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                return;
            }

            // 检查种子是否超过MC正常种子边界（绝对值超过2^63-1）
            long seed;
            try {
                seed = Long.parseLong(seedText);
            } catch (NumberFormatException e) {
                JOptionPane.showMessageDialog(this, getString("error.seedOutOfRange"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                return;
            }

            // 验证线程数
            String threadText = searchThreadCountField.getText().trim();
            double threadDouble;
            try {
                threadDouble = Double.parseDouble(threadText);
                if (threadDouble != Math.floor(threadDouble)) {
                    JOptionPane.showMessageDialog(this, getString("error.threadCountMustBeInteger"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                    return;
                }
            } catch (NumberFormatException e) {
                JOptionPane.showMessageDialog(this, getString("error.threadCountFormatError"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                return;
            }

            int threadCount = (int) threadDouble;
            if (threadCount < 1) {
                JOptionPane.showMessageDialog(this, getString("error.threadCountRequired"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                return;
            }

            // 检查线程数是否超过CPU核数
            int cpuThreads = Runtime.getRuntime().availableProcessors();
            if (threadCount > cpuThreads) {
                int result = JOptionPane.showConfirmDialog(
                        this,
                        getString("error.threadCountExceedsCPU", cpuThreads, cpuThreads),
                        getString("prompt.adjustThreadCount"),
                        JOptionPane.YES_NO_OPTION,
                        JOptionPane.QUESTION_MESSAGE
                );
                if (result == JOptionPane.YES_OPTION) {
                    threadCount = cpuThreads;
                    searchThreadCountField.setText(String.valueOf(cpuThreads));
                } else {
                    return;
                }
            }

            boolean fastMode = isSearchFastMode();
            int minArea = parseMinRiverArea(searchMinRiverAreaField, fastMode);
            if (minArea < 0) {
                JOptionPane.showMessageDialog(this, getString("error.minRiverAreaInvalid"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                return;
            }

            float riverWeight = parseRiverWeight(searchRiverWeightField);
            if (riverWeight < 0) {
                JOptionPane.showMessageDialog(this, getString("error.riverWeightInvalid"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                return;
            }

            // 精采样层范围（B1）：硬校验 + 两条非阻断软警告
            YRange yRange = readAndValidateYRange(searchYMinField, searchYMaxField);
            if (yRange == null) {
                return;
            }

            // 验证XZ坐标
            String minXText = minXField.getText().trim();
            String maxXText = maxXField.getText().trim();
            String minZText = minZField.getText().trim();
            String maxZText = maxZField.getText().trim();

            // 检查是否为整数
            double minXDouble, maxXDouble, minZDouble, maxZDouble;
            try {
                minXDouble = Double.parseDouble(minXText);
                if (minXDouble != Math.floor(minXDouble)) {
                    JOptionPane.showMessageDialog(this, getString("error.minXMustBeInteger"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                    minXField.setText(String.valueOf(DEFAULT_MIN_X));
                    return;
                }
            } catch (NumberFormatException e) {
                JOptionPane.showMessageDialog(this, getString("error.minXFormatError"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                minXField.setText(String.valueOf(DEFAULT_MIN_X));
                return;
            }

            try {
                maxXDouble = Double.parseDouble(maxXText);
                if (maxXDouble != Math.floor(maxXDouble)) {
                    JOptionPane.showMessageDialog(this, getString("error.maxXMustBeInteger"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                    maxXField.setText(String.valueOf(DEFAULT_MAX_X));
                    return;
                }
            } catch (NumberFormatException e) {
                JOptionPane.showMessageDialog(this, getString("error.maxXFormatError"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                maxXField.setText(String.valueOf(DEFAULT_MAX_X));
                return;
            }

            try {
                minZDouble = Double.parseDouble(minZText);
                if (minZDouble != Math.floor(minZDouble)) {
                    JOptionPane.showMessageDialog(this, getString("error.minZMustBeInteger"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                    minZField.setText(String.valueOf(DEFAULT_MIN_Z));
                    return;
                }
            } catch (NumberFormatException e) {
                JOptionPane.showMessageDialog(this, getString("error.minZFormatError"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                minZField.setText(String.valueOf(DEFAULT_MIN_Z));
                return;
            }

            try {
                maxZDouble = Double.parseDouble(maxZText);
                if (maxZDouble != Math.floor(maxZDouble)) {
                    JOptionPane.showMessageDialog(this, getString("error.maxZMustBeInteger"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                    maxZField.setText(String.valueOf(DEFAULT_MAX_Z));
                    return;
                }
            } catch (NumberFormatException e) {
                JOptionPane.showMessageDialog(this, getString("error.maxZFormatError"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                maxZField.setText(String.valueOf(DEFAULT_MAX_Z));
                return;
            }

            int minX = (int) minXDouble;
            int maxX = (int) maxXDouble;
            int minZ = (int) minZDouble;
            int maxZ = (int) maxZDouble;

            if (minX >= maxX) {
                JOptionPane.showMessageDialog(this, getString("error.minXGreaterThanMaxX"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                return;
            }

            if (minZ >= maxZ) {
                JOptionPane.showMessageDialog(this, getString("error.minZGreaterThanMaxZ"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                return;
            }

            long searchArea = (long) (maxX - minX + 1) * (maxZ - minZ + 1);
            if (searchArea > LowYDripstoneCaveSearchRunner.MAX_SEARCH_AREA_BLOCKS) {
                JOptionPane.showMessageDialog(this, getString("error.searchAreaTooLarge"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                return;
            }
            int searchMinX = minX - LowYDripstoneCaveSearchRunner.RING_OUTER;
            int searchMaxX = maxX + LowYDripstoneCaveSearchRunner.RING_OUTER;
            int searchMinZ = minZ - LowYDripstoneCaveSearchRunner.RING_OUTER;
            int searchMaxZ = maxZ + LowYDripstoneCaveSearchRunner.RING_OUTER;
            int phase1Step = fastMode
                ? LowYDripstoneCaveSearchRunner.PHASE1_GRID_STEP_FAST
                : LowYDripstoneCaveSearchRunner.PHASE1_GRID_STEP_PRECISE;
            int baseX1 = (searchMinX / phase1Step) * phase1Step;
            int baseZ1 = (searchMinZ / phase1Step) * phase1Step;
            long widthSteps1 = (searchMaxX - baseX1) / phase1Step + 1;
            long heightSteps1 = (searchMaxZ - baseZ1) / phase1Step + 1;
            long totalGrid = widthSteps1 * heightSteps1;
            if (totalGrid > LowYDripstoneCaveSearchRunner.MAX_SEARCH_AREA_BLOCKS) {
                JOptionPane.showMessageDialog(this, getString("error.searchAreaTooLarge"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                return;
            }

            // 检查世界边界：minX < -30000000, maxX > 30000000, minZ < -30000000, maxZ > 30000000
            boolean outOfBounds = minX < BOUNDARY_MIN_X || maxX > BOUNDARY_MAX_X || minZ < BOUNDARY_MIN_Z || maxZ > BOUNDARY_MAX_Z;

            if (outOfBounds) {
                int result = JOptionPane.showConfirmDialog(
                        this,
                        getString("error.outOfBounds"),
                        getString("prompt.warning"),
                        JOptionPane.YES_NO_OPTION,
                        JOptionPane.WARNING_MESSAGE
                );
                if (result != JOptionPane.YES_OPTION) {
                    return;
                }
            }

            float yoScore = WeirdnessYOffset.score(seed);
            if (searchArea >= WeirdnessYOffset.MIN_SEARCH_AREA
                    && yoScore < WeirdnessYOffset.LUCKY_BELOW) {
                int choice = askFastSearch();
                if (choice == 0) {
                    openFastSearchWithSingleSeedInputs(seed, threadCount, minX, maxX, minZ, maxZ);
                    return;
                }
                if (choice != 1) {
                    return;
                }
            }

            lastSearchSeed = seed;
            lastSearchMinX = minX;
            lastSearchMaxX = maxX;
            lastSearchMinZ = minZ;
            lastSearchMaxZ = maxZ;
            lastSearchMinArea = minArea;
            lastSearchThreadCount = threadCount;
            lastSearchYMin = yRange.yMin();
            lastSearchYMax = yRange.yMax();

            isSearchRunning = true;
            isSearchPaused = false;
            searchStartButton.setEnabled(false);
            searchPauseButton.setEnabled(true);
            searchPauseButton.setText(getString("button.pause"));
            searchStopButton.setEnabled(true);
            searchResetButton.setEnabled(false);
            if (searchResetToWorldBorderButton != null) searchResetToWorldBorderButton.setEnabled(false);
            searchSeedField.setEnabled(false);
            searchThreadCountField.setEnabled(false);
            searchMinRiverAreaField.setEnabled(false);
            searchMinRiverRatioField.setEnabled(false);
            searchRiverWeightField.setEnabled(false);
            setYRangeFieldsEnabled(false, false);
            if (searchFastModeCheckBox != null) searchFastModeCheckBox.setEnabled(false);
            if (searchAllowGpuCheckBox != null) searchAllowGpuCheckBox.setEnabled(false);
            if (searchMcVersionComboBox != null) searchMcVersionComboBox.setEnabled(false);
            applyBoundFieldEnableState(false);
            if (languageComboBox != null) languageComboBox.setEnabled(false);
            final long resultToken = singleSearchResultToken.incrementAndGet();
            searchResultArea.setText("");
            searchProgressBar.setIndeterminate(true);
            searchProgressBar.setValue(0);
            searchProgressBar.setString(getString("remainingTime.calculating"));
            searchElapsedTimeLabel.setText(getString("elapsedTime", formatTime(0)));
            searchRemainingTimeLabel.setText(getString("remainingTime.calculating"));

            searchRunner = new LowYDripstoneCaveSearchRunner();
            if (!searchRunner.startRiverSearch(seed, minX, maxX, minZ, maxZ, minArea, riverWeight,
                yRange.yMin(), yRange.yMax(), threadCount, fastMode,
                selectedMcVersion(searchMcVersionComboBox),
                fastMode ? LowYDripstoneCaveSearchRunner.SEARCH_MODE_FAST : LowYDripstoneCaveSearchRunner.SEARCH_MODE_PRECISE,
                searchAllowGpuCheckBox != null && searchAllowGpuCheckBox.isSelected(),
                info -> updateCaveSearchProgress(resultToken, info),
                line -> addSearchResult(resultToken, line))) {
                isSearchRunning = false;
                enableSearchControls();
                JOptionPane.showMessageDialog(this, getString("error.searchBusy"), getString("prompt.error"), JOptionPane.WARNING_MESSAGE);
            }

        } catch (NumberFormatException e) {
            JOptionPane.showMessageDialog(this, getString("error.invalidNumber"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
        }
    }

    private void toggleSearchPause() {
        if (searchRunner == null || !isSearchRunning) return;
        if (isSearchPaused) {
            searchRunner.resume();
            isSearchPaused = false;
            searchPauseButton.setText(getString("button.pause"));
        } else {
            searchRunner.pause();
            isSearchPaused = true;
            searchPauseButton.setText(getString("button.resume"));
        }
        // 运行中（含暂停）不允许改线程数；JNI 线程数仅在开始搜索时传入
        searchThreadCountField.setEnabled(false);
    }

    private void stopSearch() {
        if (searchRunner == null || !isSearchRunning) {
            return;
        }
        searchRunner.stop();
        singleSearchResultToken.incrementAndGet();
        enableSearchControls();
        if (searchProgressBar != null) {
            searchProgressBar.setIndeterminate(false);
        }
        searchRemainingTimeLabel.setText(getString("remainingTime.stopped"));
    }

    private void resetSearchToDefaults() {
        applySearchBounds(DEFAULT_MIN_X, DEFAULT_MAX_X, DEFAULT_MIN_Z, DEFAULT_MAX_Z);
    }

    private void resetSearchToWorldBorder() {
        applySearchBounds(BOUNDARY_MIN_X, BOUNDARY_MAX_X, BOUNDARY_MIN_Z, BOUNDARY_MAX_Z);
        applySearchMinRiverAreaPercent(WORLD_BORDER_RIVER_RATIO_UI);
    }

    /** Set single-seed tab min weighted area + ratio (clamped to current fast/precise limits). */
    private void applySearchMinRiverAreaPercent(double ratioPercent) {
        if (searchMinRiverAreaField == null || searchMinRiverRatioField == null) {
            return;
        }
        double minRatio = minRiverRatioUi(isSearchFastMode());
        double ratio = Math.max(minRatio, Math.min(MAX_RIVER_RATIO_UI, ratioPercent));
        int minArea = minRiverAreaUi(isSearchFastMode());
        double full = currentFullArea(searchYMinField, searchYMaxField);
        int area = (int) Math.round(full * ratio / 100.0);
        area = Math.max(minArea, Math.min(MAX_RIVER_AREA_UI, area));
        searchRiverParamUpdating = true;
        try {
            searchMinRiverAreaField.setText(String.valueOf(area));
            searchMinRiverRatioField.setText(String.format("%.2f", ratio));
        } finally {
            searchRiverParamUpdating = false;
        }
    }

    private void applySearchBounds(int minX, int maxX, int minZ, int maxZ) {
        long side = (long) maxX - minX + 1;
        if (squareSideCheckBox != null) {
            squareSideCheckBox.setSelected(true);
        }
        if (squareSideField != null) {
            squareSideUpdating = true;
            squareSideField.setText(String.valueOf(side));
            squareSideUpdating = false;
        }
        minXField.setText(String.valueOf(minX));
        maxXField.setText(String.valueOf(maxX));
        minZField.setText(String.valueOf(minZ));
        maxZField.setText(String.valueOf(maxZ));
        applyBoundFieldEnableState(!isSearchRunning);
        applySquareSideToBounds();
    }

    private void onSquareSideModeToggled() {
        applyBoundFieldEnableState(!isSearchRunning);
        if (squareSideCheckBox != null && squareSideCheckBox.isSelected()) {
            applySquareSideToBounds();
        }
    }

    private void applyBoundFieldEnableState(boolean allowEdit) {
        boolean squareMode = squareSideCheckBox != null && squareSideCheckBox.isSelected();
        if (squareSideCheckBox != null) {
            squareSideCheckBox.setEnabled(allowEdit);
        }
        if (squareSideField != null) {
            squareSideField.setEnabled(allowEdit && squareMode);
        }
        boolean boundsEditable = allowEdit && !squareMode;
        if (minXField != null) {
            minXField.setEnabled(boundsEditable);
        }
        if (maxXField != null) {
            maxXField.setEnabled(boundsEditable);
        }
        if (minZField != null) {
            minZField.setEnabled(boundsEditable);
        }
        if (maxZField != null) {
            maxZField.setEnabled(boundsEditable);
        }
    }

    /** Fill min/max from square side length centered at (0, 0). Side = max - min + 1. */
    private void applySquareSideToBounds() {
        if (squareSideUpdating || squareSideCheckBox == null || !squareSideCheckBox.isSelected()) {
            return;
        }
        if (squareSideField == null || minXField == null) {
            return;
        }
        String text = squareSideField.getText().trim();
        if (text.isEmpty()) {
            return;
        }
        try {
            long side = Long.parseLong(text);
            if (side < 1) {
                return;
            }
            long min = -side / 2;
            long max = min + side - 1;
            if (min < Integer.MIN_VALUE || max > Integer.MAX_VALUE) {
                return;
            }
            squareSideUpdating = true;
            minXField.setText(String.valueOf((int) min));
            maxXField.setText(String.valueOf((int) max));
            minZField.setText(String.valueOf((int) min));
            maxZField.setText(String.valueOf((int) max));
            squareSideUpdating = false;
            checkSearchParameterChange();
        } catch (NumberFormatException ignored) {
            // wait until the field holds a valid integer
        }
    }

    private void onListSquareSideModeToggled() {
        applyListBoundFieldEnableState(!isListSearchRunning);
        if (listSquareSideCheckBox != null && listSquareSideCheckBox.isSelected()) {
            applyListSquareSideToBounds();
        }
    }

    private void applyListBoundFieldEnableState(boolean allowEdit) {
        boolean squareMode = listSquareSideCheckBox != null && listSquareSideCheckBox.isSelected();
        if (listSquareSideCheckBox != null) {
            listSquareSideCheckBox.setEnabled(allowEdit);
        }
        if (listSquareSideField != null) {
            listSquareSideField.setEnabled(allowEdit && squareMode);
        }
        boolean boundsEditable = allowEdit && !squareMode;
        if (listMinXField != null) {
            listMinXField.setEnabled(boundsEditable);
        }
        if (listMaxXField != null) {
            listMaxXField.setEnabled(boundsEditable);
        }
        if (listMinZField != null) {
            listMinZField.setEnabled(boundsEditable);
        }
        if (listMaxZField != null) {
            listMaxZField.setEnabled(boundsEditable);
        }
    }

    private void applyListSquareSideToBounds() {
        if (listSquareSideUpdating || listSquareSideCheckBox == null || !listSquareSideCheckBox.isSelected()) {
            return;
        }
        if (listSquareSideField == null || listMinXField == null) {
            return;
        }
        String text = listSquareSideField.getText().trim();
        if (text.isEmpty()) {
            return;
        }
        try {
            long side = Long.parseLong(text);
            if (side < 1) {
                return;
            }
            long min = -side / 2;
            long max = min + side - 1;
            if (min < Integer.MIN_VALUE || max > Integer.MAX_VALUE) {
                return;
            }
            listSquareSideUpdating = true;
            listMinXField.setText(String.valueOf((int) min));
            listMaxXField.setText(String.valueOf((int) max));
            listMinZField.setText(String.valueOf((int) min));
            listMaxZField.setText(String.valueOf((int) max));
            listSquareSideUpdating = false;
            checkListSearchParameterChange();
        } catch (NumberFormatException ignored) {
            // wait until the field holds a valid integer
        }
    }

    // 创建从种子列表搜索面板
    private JPanel createListSearchPanel() {
        JPanel mainPanel = new JPanel(new BorderLayout());
        mainPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        // 左侧：输入和进度
        JPanel leftPanel = new JPanel(new BorderLayout());

        // 输入区域
        JPanel inputPanel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.anchor = GridBagConstraints.WEST;

        // Seed 文件选择
        gbc.gridx = 0;
        gbc.gridy = 0;
        listSearchSeedFileTitleLabel = new JLabel(getString("label.seedFile"));
        listSearchSeedFileTitleLabel.setFont(getLoadedFont());
        inputPanel.add(listSearchSeedFileTitleLabel, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        JPanel seedFilePanel = new JPanel(new BorderLayout());
        listSearchSeedFileButton = new JButton(getString("button.selectFile"));
        listSearchSeedFileButton.addActionListener(e -> selectSeedFile());
        listSearchSeedFileLabel = new JLabel(getString("label.noFileSelected"));
        listSearchSeedFileLabel.setFont(getLoadedFont());
        seedFilePanel.add(listSearchSeedFileButton, BorderLayout.WEST);
        seedFilePanel.add(listSearchSeedFileLabel, BorderLayout.CENTER);
        inputPanel.add(seedFilePanel, gbc);

        // Thread Count 输入
        gbc.gridx = 0;
        gbc.gridy = 1;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        listSearchThreadCountLabel = new JLabel(getString("label.threadCount"));
        listSearchThreadCountLabel.setFont(getLoadedFont());
        inputPanel.add(listSearchThreadCountLabel, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        listSearchThreadCountField = new JTextField(String.valueOf(Runtime.getRuntime().availableProcessors()), 20);
        listSearchThreadCountField.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusLost(java.awt.event.FocusEvent e) {
                validateIntegerInput(listSearchThreadCountField, getString("label.threadCount").replace(":", ""));
            }
        });
        inputPanel.add(listSearchThreadCountField, gbc);

        // 最低河流面积
        gbc.gridx = 0;
        gbc.gridy = 2;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        listSearchMinRiverAreaLabel = new JLabel(getString("label.minRiverArea"));
        listSearchMinRiverAreaLabel.setFont(getLoadedFont());
        inputPanel.add(listSearchMinRiverAreaLabel, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        listMinRiverAreaField = new JTextField(String.valueOf(DEFAULT_RIVER_AREA_UI), 20);
        listMinRiverAreaField.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusLost(java.awt.event.FocusEvent e) {
                syncListRatioFromArea();
            }
        });
        inputPanel.add(listMinRiverAreaField, gbc);

        // 最低河流群系占比
        gbc.gridx = 0;
        gbc.gridy = 3;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        listSearchMinRiverRatioLabel = new JLabel(getString("label.minRiverRatio"));
        listSearchMinRiverRatioLabel.setFont(getLoadedFont());
        inputPanel.add(listSearchMinRiverRatioLabel, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        listMinRiverRatioField = new JTextField(String.format("%.2f", DEFAULT_RIVER_RATIO_UI), 20);
        listMinRiverRatioField.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusLost(java.awt.event.FocusEvent e) {
                syncListAreaFromRatio();
            }
        });
        inputPanel.add(listMinRiverRatioField, gbc);

        // 河流折算系数
        gbc.gridx = 0;
        gbc.gridy = 4;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        listSearchRiverWeightLabel = new JLabel(getString("label.riverWeight"));
        listSearchRiverWeightLabel.setFont(getLoadedFont());
        inputPanel.add(listSearchRiverWeightLabel, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        listRiverWeightField = new JTextField(String.format("%.2f", DEFAULT_RIVER_WEIGHT_UI), 20);
        listRiverWeightField.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusLost(java.awt.event.FocusEvent e) {
                validateRiverWeightInput(listRiverWeightField);
            }
        });
        inputPanel.add(listRiverWeightField, gbc);

        // 精采样 Y 范围下限（B1）
        gbc.gridx = 0;
        gbc.gridy = 6;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        listSearchYMinLabel = new JLabel(getString("label.yMin"));
        listSearchYMinLabel.setFont(getLoadedFont());
        inputPanel.add(listSearchYMinLabel, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        listYMinField = new JTextField(String.valueOf(DEFAULT_Y_MIN_UI), 20);
        listYMinField.setToolTipText(getString("hint.yRange"));
        inputPanel.add(listYMinField, gbc);

        // 精采样 Y 范围上限（B1）
        gbc.gridx = 0;
        gbc.gridy = 5;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        listSearchYMaxLabel = new JLabel(getString("label.yMax"));
        listSearchYMaxLabel.setFont(getLoadedFont());
        inputPanel.add(listSearchYMaxLabel, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        listYMaxField = new JTextField(String.valueOf(DEFAULT_Y_MAX_UI), 20);
        listYMaxField.setToolTipText(getString("hint.yRange"));
        inputPanel.add(listYMaxField, gbc);
        attachYRangeValidation(listYMinField, listYMaxField, this::syncListRatioFromArea);

        // MinX 输入
        gbc.gridx = 0;
        gbc.gridy = 7;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        listSearchMinXLabel = new JLabel(getString("label.minX"));
        listSearchMinXLabel.setFont(getLoadedFont());
        inputPanel.add(listSearchMinXLabel, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        listMinXField = new JTextField(String.valueOf(DEFAULT_LIST_MIN_X), 20);
        listMinXField.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusLost(java.awt.event.FocusEvent e) {
                validateIntegerInput(listMinXField, getString("label.minX").replace(":", ""));
            }
        });
        inputPanel.add(listMinXField, gbc);

        // MaxX 输入
        gbc.gridx = 0;
        gbc.gridy = 8;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        listSearchMaxXLabel = new JLabel(getString("label.maxX"));
        listSearchMaxXLabel.setFont(getLoadedFont());
        inputPanel.add(listSearchMaxXLabel, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        listMaxXField = new JTextField(String.valueOf(DEFAULT_LIST_MAX_X), 20);
        listMaxXField.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusLost(java.awt.event.FocusEvent e) {
                validateIntegerInput(listMaxXField, getString("label.maxX").replace(":", ""));
            }
        });
        inputPanel.add(listMaxXField, gbc);

        // MinZ 输入
        gbc.gridx = 0;
        gbc.gridy = 9;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        listSearchMinZLabel = new JLabel(getString("label.minZ"));
        listSearchMinZLabel.setFont(getLoadedFont());
        inputPanel.add(listSearchMinZLabel, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        listMinZField = new JTextField(String.valueOf(DEFAULT_LIST_MIN_Z), 20);
        listMinZField.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusLost(java.awt.event.FocusEvent e) {
                validateIntegerInput(listMinZField, getString("label.minZ").replace(":", ""));
            }
        });
        inputPanel.add(listMinZField, gbc);

        // MaxZ 输入
        gbc.gridx = 0;
        gbc.gridy = 10;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        listSearchMaxZLabel = new JLabel(getString("label.maxZ"));
        listSearchMaxZLabel.setFont(getLoadedFont());
        inputPanel.add(listSearchMaxZLabel, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        listMaxZField = new JTextField(String.valueOf(DEFAULT_LIST_MAX_Z), 20);
        listMaxZField.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusLost(java.awt.event.FocusEvent e) {
                validateIntegerInput(listMaxZField, getString("label.maxZ").replace(":", ""));
            }
        });
        inputPanel.add(listMaxZField, gbc);

        // 正方形区域边长（勾选后按中心 0,0 填入 min/max）
        gbc.gridx = 0;
        gbc.gridy = 11;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        listSquareSideCheckBox = new JCheckBox(getString("label.squareSide"));
        listSquareSideCheckBox.setFont(getLoadedFont());
        inputPanel.add(listSquareSideCheckBox, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        long listDefaultSide = (long) DEFAULT_LIST_MAX_X - DEFAULT_LIST_MIN_X + 1;
        listSquareSideField = new JTextField(String.valueOf(listDefaultSide), 20);
        listSquareSideCheckBox.setSelected(true);
        listSquareSideCheckBox.addActionListener(e -> onListSquareSideModeToggled());
        listSquareSideField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                applyListSquareSideToBounds();
            }

            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                applyListSquareSideToBounds();
            }

            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                applyListSquareSideToBounds();
            }
        });
        listSquareSideField.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusLost(java.awt.event.FocusEvent e) {
                validateIntegerInput(listSquareSideField, getString("label.squareSide").replace(":", ""));
            }
        });
        inputPanel.add(listSquareSideField, gbc);
        applyListBoundFieldEnableState(true);
        applyListSquareSideToBounds();

        // Minecraft 版本
        gbc.gridx = 0;
        gbc.gridy = 12;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        listMcVersionLabel = new JLabel(getString("label.mcVersion"));
        listMcVersionLabel.setFont(getLoadedFont());
        inputPanel.add(listMcVersionLabel, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        listMcVersionComboBox = new JComboBox<>(SUPPORTED_MC_VERSIONS);
        listMcVersionComboBox.setSelectedItem(DEFAULT_MC_VERSION);
        listMcVersionComboBox.setFont(getLoadedFont());
        inputPanel.add(listMcVersionComboBox, gbc);

        // 快速模式（列表页最后一项）
        gbc.gridx = 0;
        gbc.gridy = 13;
        gbc.gridwidth = 2;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        listFastModeCheckBox = new JCheckBox(getString("label.fastMode"), true);
        listFastModeCheckBox.setFont(getLoadedFont());
        listFastModeCheckBox.addActionListener(e -> onFastModeToggled(false));
        inputPanel.add(listFastModeCheckBox, gbc);
        gbc.gridwidth = 1;

        // 允许调用 GPU（列表页）
        gbc.gridx = 0;
        gbc.gridy = 14;
        gbc.gridwidth = 2;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        listAllowGpuCheckBox = new JCheckBox(getString("label.allowGpu"), false);
        listAllowGpuCheckBox.setFont(getLoadedFont());
        listAllowGpuCheckBox.setToolTipText(getString("hint.allowGpuNote"));
        inputPanel.add(listAllowGpuCheckBox, gbc);
        gbc.gridwidth = 1;

        // 列表 Tab 内面积↔占比：仅 focusLost 时联动，避免输入时被覆盖

        // 按钮区域
        JPanel buttonPanel = new JPanel(new FlowLayout());
        listSearchStartButton = new JButton(getString("button.startSearch"));
        listSearchPauseButton = new JButton(getString("button.pause"));
        listSearchStopButton = new JButton(getString("button.stop"));
        listSearchResetButton = new JButton(getString("button.resetList"));
        listSearchPauseButton.setEnabled(false);
        listSearchStopButton.setEnabled(false);
        buttonPanel.add(listSearchStartButton);
        buttonPanel.add(listSearchPauseButton);
        buttonPanel.add(listSearchStopButton);
        buttonPanel.add(listSearchResetButton);

        // Static credit text above buttons
        JPanel creditPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
        creditPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        listSearchCreditLabel = new JLabel(buildCreditText());
        listSearchCreditLabel.setFont(getLoadedFont());
        creditPanel.add(listSearchCreditLabel);

        // 将 credit 和按钮放在一个容器中，credit 在上，按钮在下
        JPanel creditButtonPanel = new JPanel(new BorderLayout());
        creditButtonPanel.add(creditPanel, BorderLayout.NORTH);
        creditButtonPanel.add(buttonPanel, BorderLayout.SOUTH);

        // 进度区域
        JPanel progressPanel = new JPanel(new GridBagLayout());
        GridBagConstraints pgc = new GridBagConstraints();
        pgc.insets = new Insets(5, 5, 5, 5);
        pgc.anchor = GridBagConstraints.WEST;
        pgc.fill = GridBagConstraints.HORIZONTAL;
        pgc.weightx = 1.0;

        pgc.gridx = 0;
        pgc.gridy = 0;
        pgc.gridwidth = 2;
        listSearchProgressBar = new JProgressBar(0, 100);
        listSearchProgressBar.setStringPainted(true);
        listSearchProgressBar.setString(getString("progress.total", 0, 0, 0.0));
        progressPanel.add(listSearchProgressBar, pgc);

        pgc.gridwidth = 1;
        pgc.gridy = 1;
        listSearchElapsedTimeLabel = new JLabel(getString("elapsedTime", formatTime(0)));
        progressPanel.add(listSearchElapsedTimeLabel, pgc);

        pgc.gridy = 2;
        listSearchCurrentSeedProgressLabel = new JLabel(getString("currentSeed.default"));
        listSearchCurrentSeedProgressLabel.setFont(getLoadedFont());
        progressPanel.add(listSearchCurrentSeedProgressLabel, pgc);

        pgc.gridy = 3;
        listSearchRemainingTimeLabel = new JLabel(getString("remainingTime.calculating"));
        progressPanel.add(listSearchRemainingTimeLabel, pgc);

        leftPanel.add(inputPanel, BorderLayout.NORTH);
        leftPanel.add(creditButtonPanel, BorderLayout.CENTER);

        // 将进度区域放在另一个容器中
        JPanel leftBottomPanel = new JPanel(new BorderLayout());
        leftBottomPanel.add(progressPanel, BorderLayout.CENTER);

        JPanel leftContainer = new JPanel(new BorderLayout());
        leftContainer.add(leftPanel, BorderLayout.CENTER);
        leftContainer.add(leftBottomPanel, BorderLayout.SOUTH);

        // 右侧：结果显示
        listSearchRightPanel = new JPanel(new BorderLayout());
        listSearchRightPanel.setBorder(BorderFactory.createTitledBorder(getString("result.border")));
        listSearchResultArea = new JTextArea();
        listSearchResultArea.setEditable(false);
        listSearchResultArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        JScrollPane scrollPane = new JScrollPane(listSearchResultArea);
        scrollPane.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_ALWAYS);
        JPanel exportPanel = new JPanel(new FlowLayout());
        listSearchExportButton = new JButton(getString("button.export"));
        listSearchExportButton.addActionListener(e -> exportListSearchResults());
        listSearchExportSeedListButton = new JButton(getString("button.exportSeedList"));
        listSearchExportSeedListButton.addActionListener(e -> exportSeedList());
        listSortByAreaButton = new JButton(getString("button.sortByArea"));
        listSortByAreaButton.addActionListener(e -> sortListByArea());
        listSortByDistanceButton = new JButton(getString("button.sortByDistance"));
        listSortByDistanceButton.addActionListener(e -> sortListByDistance());
        exportPanel.add(listSearchExportButton);
        exportPanel.add(listSearchExportSeedListButton);
        exportPanel.add(listSortByAreaButton);
        exportPanel.add(listSortByDistanceButton);
        listSearchRightPanel.add(scrollPane, BorderLayout.CENTER);
        listSearchRightPanel.add(exportPanel, BorderLayout.SOUTH);

        // 使用 JSplitPane 分割
        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, leftContainer, listSearchRightPanel);
        splitPane.setDividerLocation(600);
        splitPane.setResizeWeight(0.5);

        mainPanel.add(splitPane, BorderLayout.CENTER);

        // 添加事件监听
        listSearchStartButton.addActionListener(e -> startListSearch());
        listSearchPauseButton.addActionListener(e -> toggleListSearchPause());
        listSearchStopButton.addActionListener(e -> stopListSearch());
        listSearchResetButton.addActionListener(e -> resetListSearchToDefaults());

        // 添加输入字段监听，检测参数变化
        addListSearchParameterListeners();

        return mainPanel;
    }

    private void updateCaveSearchProgress(long resultToken, LowYDripstoneCaveSearchRunner.ProgressInfo info) {
        SwingUtilities.invokeLater(() -> {
            if (resultToken != singleSearchResultToken.get()) {
                return;
            }
            if (info.done()) {
                if (resultToken != singleSearchResultToken.get()) {
                    return;
                }
                singleSearchResultToken.incrementAndGet();
                if (!isSearchRunning) {
                    return;
                }
                enableSearchControls();
                searchProgressBar.setIndeterminate(false);
                searchProgressBar.setValue(100);
                searchProgressBar.setString(getString("progress.complete", info.processed(), info.total()));
                searchRemainingTimeLabel.setText(getString("remainingTime.completed"));
                return;
            }
            if (!isSearchRunning) return;

            searchProgressBar.setIndeterminate(false);
            int progress = (int) Math.min(100, info.percentage());
            searchProgressBar.setValue(progress);
            String stageKey = (info.phase() == 0) ? "progress.stage0"
                    : ((info.phase() == 2 || info.phase() == -1) ? "progress.stage2" : "progress.stage1");
            searchProgressBar.setString(getString(stageKey, info.processed(), info.total(), info.percentage()));

            searchElapsedTimeLabel.setText(getString("elapsedTime", formatTime(info.elapsedMs())));
            if (isSearchPaused) {
                searchRemainingTimeLabel.setText(getString("remainingTime.paused"));
                return;
            }
            if (info.phase() == -1) {
                searchRemainingTimeLabel.setText(getString("remainingTime.calculating"));
                return;
            }
            searchRemainingTimeLabel.setText(info.remainingMs() > 0
                    ? getString("remainingTime", formatTime(info.remainingMs()))
                    : getString("remainingTime.calculating"));
        });
    }

    private void enableSearchControls() {
        isSearchRunning = false;
        isSearchPaused = false;
        searchStartButton.setEnabled(true);
        searchPauseButton.setEnabled(false);
        searchPauseButton.setText(getString("button.pause"));
        searchStopButton.setEnabled(false);
        searchResetButton.setEnabled(true);
        if (searchResetToWorldBorderButton != null) searchResetToWorldBorderButton.setEnabled(true);
        searchSeedField.setEnabled(true);
        searchThreadCountField.setEnabled(true);
        searchMinRiverAreaField.setEnabled(true);
        searchMinRiverRatioField.setEnabled(true);
        searchRiverWeightField.setEnabled(true);
        setYRangeFieldsEnabled(true, false);
        if (searchFastModeCheckBox != null) searchFastModeCheckBox.setEnabled(true);
        if (searchAllowGpuCheckBox != null) searchAllowGpuCheckBox.setEnabled(true);
        if (searchMcVersionComboBox != null) searchMcVersionComboBox.setEnabled(true);
        applyBoundFieldEnableState(true);
        if (languageComboBox != null) languageComboBox.setEnabled(true);
    }

    private void addSearchResult(long resultToken, String result) {
        SwingUtilities.invokeLater(() -> {
            if (resultToken != singleSearchResultToken.get()) {
                return;
            }
            if (result == null || result.isEmpty()) {
                return;
            }
            searchResultArea.append(result);
            if (!result.endsWith("\n")) {
                searchResultArea.append("\n");
            }
            searchResultArea.setCaretPosition(searchResultArea.getDocument().getLength());
        });
    }

    private void exportSearchResults() {
        String resultText = searchResultArea.getText();
        if (resultText.trim().isEmpty()) {
            JOptionPane.showMessageDialog(this, getString("error.noResultsToExport"), getString("prompt.information"), JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle(getString("dialog.exportResults"));
        fileChooser.setFileFilter(new FileNameExtensionFilter(getString("dialog.textFiles"), "txt"));
        fileChooser.setSelectedFile(new File(getString("file.searchOutput")));

        int result = fileChooser.showSaveDialog(this);
        if (result == JFileChooser.APPROVE_OPTION) {
            File file = fileChooser.getSelectedFile();
            try (PrintWriter writer = new PrintWriter(new FileWriter(file))) {
                // 导出所有结果，包括带有"x"标记的无法生成的结果
                writer.print("# model=" + modelTag(false) + "\n");
                writer.print(resultText);
                JOptionPane.showMessageDialog(this, getString("success.export"), getString("prompt.success"), JOptionPane.INFORMATION_MESSAGE);
            } catch (IOException e) {
                JOptionPane.showMessageDialog(this, getString("error.exportFailed", e.getMessage()), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
            }
        }
    }


    private String formatTime(long milliseconds) {
        long totalSeconds = milliseconds / 1000;
        long days = totalSeconds / 86400;
        long hours = (totalSeconds % 86400) / 3600;
        long minutes = (totalSeconds % 3600) / 60;
        long seconds = totalSeconds % 60;
        return getString("time.format", days, hours, minutes, seconds);
    }

    /**
     * 设置窗口图标
     * 图标文件应放在 src/main/resources/icon.png 或 icon.ico
     */
    private void setWindowIcon() {
        try {
            // 尝试从资源文件加载图标
            java.net.URL iconURL = getClass().getResource("/icon.png");
            if (iconURL == null) {
                iconURL = getClass().getResource("/icon.ico");
            }
            if (iconURL != null) {
                ImageIcon icon = new ImageIcon(iconURL);
                setIconImage(icon.getImage());
            } else {
                // 如果没有找到图标文件，可以创建一个简单的默认图标
                // 或者使用系统默认图标（不设置）
                System.out.println("提示: 未找到图标文件 (icon.png 或 icon.ico)，使用系统默认图标");
            }
        } catch (Exception e) {
            System.err.println("设置图标时出错: " + e.getMessage());
        }
    }

    /**
     * 设置字体
     * 从资源文件加载 font.ttf 字体
     */
    private void setChineseFont() {
        try {
            // 从资源文件加载 font.ttf
            java.io.InputStream fontStream = getClass().getResourceAsStream("/font.ttf");
            if (fontStream == null) {
                System.err.println("错误: 未找到字体文件 font.ttf，请确保文件位于 src/main/resources/font.ttf");
                return;
            }

            // 创建字体
            Font font = Font.createFont(Font.TRUETYPE_FONT, fontStream);
            fontStream.close();

            // 注册字体到系统
            GraphicsEnvironment ge = GraphicsEnvironment.getLocalGraphicsEnvironment();
            ge.registerFont(font);

            // 创建指定大小的字体并保存
            loadedFont = font.deriveFont(Font.PLAIN, 12f);

            // 设置全局字体
            UIManager.put("Label.font", loadedFont);
            UIManager.put("Button.font", loadedFont);
            UIManager.put("TextField.font", loadedFont);
            UIManager.put("TextArea.font", loadedFont);
            UIManager.put("ComboBox.font", loadedFont);
            UIManager.put("TabbedPane.font", loadedFont);
            UIManager.put("ProgressBar.font", loadedFont);
            UIManager.put("ToolTip.font", loadedFont);
            UIManager.put("Menu.font", loadedFont);
            UIManager.put("MenuItem.font", loadedFont);
            UIManager.put("CheckBox.font", loadedFont);
            UIManager.put("RadioButton.font", loadedFont);
            UIManager.put("List.font", loadedFont);
            UIManager.put("Table.font", loadedFont);
            UIManager.put("Tree.font", loadedFont);

            System.out.println("成功加载字体: " + font.getFontName() + " (大小: " + loadedFont.getSize() + ")");
        } catch (FontFormatException e) {
            System.err.println("字体文件格式错误: " + e.getMessage());
        } catch (IOException e) {
            System.err.println("读取字体文件时出错: " + e.getMessage());
        } catch (Exception e) {
            System.err.println("加载字体时出错: " + e.getMessage());
        }
    }

    /**
     * 获取加载的字体，如果未加载则返回默认字体
     */
    private Font getLoadedFont() {
        if (loadedFont != null) {
            return loadedFont;
        }
        return new Font(Font.SANS_SERIF, Font.PLAIN, 12);
    }

    /**
     * 切换语言
     */
    private void changeLanguage() {
        // 如果正在搜索或暂停，不允许切换语言
        if (isSearchRunning || isSearchPaused || isListSearchRunning || isListSearchPaused
                || isPitSearchRunning || isPitSearchPaused) {
            // 恢复原来的选择
            int idx = currentLocale.getLanguage().equals("zh") ? 0 : 1;
            if (languageComboBox != null) {
                languageComboBox.setSelectedIndex(idx);
            }
            if (pitLanguageComboBox != null) {
                pitLanguageUpdating = true;
                try {
                    pitLanguageComboBox.setSelectedIndex(idx);
                } finally {
                    pitLanguageUpdating = false;
                }
            }
            return;
        }

        // 获取选择的语言（用 index，避免中英文选项文案不一致）
        int selectedIndex = languageComboBox != null ? languageComboBox.getSelectedIndex() : -1;
        if (selectedIndex < 0) {
            return;
        }

        Locale newLocale = (selectedIndex == 0) ? new Locale("zh", "CN") : new Locale("en", "US");

        // 如果语言没有变化，不执行切换
        if (newLocale.equals(currentLocale)) {
            return;
        }

        // 重新加载ResourceBundle
        try {
            currentLocale = newLocale;
            messages = ResourceBundle.getBundle("messages", currentLocale);
        } catch (Exception e) {
            System.err.println("加载语言资源失败: " + e.getMessage());
            return;
        }


        // 更新所有UI文本
        updateUITexts();
    }

    /**
     * 更新所有UI文本
     */
    private void updateUITexts() {
        SwingUtilities.invokeLater(() -> {
            // 更新窗口标题
            setTitle(getString("window.title"));

            // 更新标签页标题
            JTabbedPane tabbedPane = (JTabbedPane) getContentPane().getComponent(0);
            if (tabbedPane != null) {
                tabbedPane.setTitleAt(0, getString("tab.singleSeedSearch"));
                tabbedPane.setTitleAt(1, getString("tab.listSearch"));
                if (tabbedPane.getTabCount() > 2) {
                    tabbedPane.setTitleAt(2, getString("tab.fullMapPitSearch"));
                }
            }

            // 更新单种子搜索面板的所有文本
            updateSingleSeedSearchTexts();

            updateListSearchTexts();

            updatePitSearchTexts();
        });
    }

    /**
     * 更新单种子搜索面板的文本
     */
    private void updateSingleSeedSearchTexts() {
        // 更新所有标签文本
        if (searchSeedLabel != null) {
            searchSeedLabel.setText(getString("label.seed"));
        }
        if (searchThreadCountLabel != null) {
            searchThreadCountLabel.setText(getString("label.threadCount"));
        }
        if (searchMinRiverAreaLabel != null) {
            searchMinRiverAreaLabel.setText(getString("label.minRiverArea"));
        }
        if (searchMinRiverRatioLabel != null) {
            searchMinRiverRatioLabel.setText(getString("label.minRiverRatio"));
        }
        if (searchRiverWeightLabel != null) {
            searchRiverWeightLabel.setText(getString("label.riverWeight"));
        }
        if (searchYMinLabel != null) {
            searchYMinLabel.setText(getString("label.yMin"));
        }
        if (searchYMaxLabel != null) {
            searchYMaxLabel.setText(getString("label.yMax"));
        }
        if (searchYMinField != null) {
            searchYMinField.setToolTipText(getString("hint.yRange"));
        }
        if (searchYMaxField != null) {
            searchYMaxField.setToolTipText(getString("hint.yRange"));
        }
        if (searchFastModeCheckBox != null) {
            searchFastModeCheckBox.setText(getString("label.fastMode"));
        }
        if (searchAllowGpuCheckBox != null) {
            searchAllowGpuCheckBox.setText(getString("label.allowGpu"));
            searchAllowGpuCheckBox.setToolTipText(getString("hint.allowGpuNote"));
        }
        if (searchMcVersionLabel != null) {
            searchMcVersionLabel.setText(getString("label.mcVersion"));
        }
        if (searchMinXLabel != null) {
            searchMinXLabel.setText(getString("label.minX"));
        }
        if (searchMaxXLabel != null) {
            searchMaxXLabel.setText(getString("label.maxX"));
        }
        if (searchMinZLabel != null) {
            searchMinZLabel.setText(getString("label.minZ"));
        }
        if (searchMaxZLabel != null) {
            searchMaxZLabel.setText(getString("label.maxZ"));
        }
        if (squareSideCheckBox != null) {
            squareSideCheckBox.setText(getString("label.squareSide"));
        }
        if (searchLanguageLabel != null) {
            searchLanguageLabel.setText(getString("label.language"));
        }

        // 更新credit文本
        if (searchCreditLabel != null) {
            searchCreditLabel.setText(buildCreditText());
        }

        // 更新右侧面板边框
        if (searchRightPanel != null) {
            searchRightPanel.setBorder(BorderFactory.createTitledBorder(getString("result.border")));
        }

        // 更新按钮文本
        if (searchStartButton != null) {
            searchStartButton.setText(getString("button.startSearch"));
        }
        if (searchPauseButton != null) {
            searchPauseButton.setText(isSearchPaused ? getString("button.resume") : getString("button.pause"));
        }
        if (searchStopButton != null) {
            searchStopButton.setText(getString("button.stop"));
        }
        if (searchResetButton != null) {
            searchResetButton.setText(getString("button.reset"));
        }
        if (searchResetToWorldBorderButton != null) {
            searchResetToWorldBorderButton.setText(getString("button.resetToWorldBorder"));
        }
        if (searchExportButton != null) {
            searchExportButton.setText(getString("button.export"));
        }
        if (searchSortButton != null) {
            searchSortButton.setText(getString("button.sort"));
        }

        // 更新进度条和标签
        if (searchProgressBar != null && !isSearchRunning) {
            searchProgressBar.setIndeterminate(false);
            searchProgressBar.setString(getString("progress.format", 0, 0, 0.0));
        }
        if (searchElapsedTimeLabel != null && !isSearchRunning) {
            searchElapsedTimeLabel.setText(getString("elapsedTime", formatTime(0)));
        }
        if (searchRemainingTimeLabel != null && !isSearchRunning) {
            searchRemainingTimeLabel.setText(getString("remainingTime.calculating"));
        }
    }

    /**
     * 更新列表搜索面板的文本
     */
    private void updateListSearchTexts() {
        // 更新所有标签文本
        if (listSearchSeedFileTitleLabel != null) {
            listSearchSeedFileTitleLabel.setText(getString("label.seedFile"));
        }
        if (listSearchThreadCountLabel != null) {
            listSearchThreadCountLabel.setText(getString("label.threadCount"));
        }
        if (listSearchMinXLabel != null) {
            listSearchMinXLabel.setText(getString("label.minX"));
        }
        if (listSearchMaxXLabel != null) {
            listSearchMaxXLabel.setText(getString("label.maxX"));
        }
        if (listSearchMinZLabel != null) {
            listSearchMinZLabel.setText(getString("label.minZ"));
        }
        if (listSearchMaxZLabel != null) {
            listSearchMaxZLabel.setText(getString("label.maxZ"));
        }
        if (listSquareSideCheckBox != null) {
            listSquareSideCheckBox.setText(getString("label.squareSide"));
        }
        if (listSearchMinRiverAreaLabel != null) {
            listSearchMinRiverAreaLabel.setText(getString("label.minRiverArea"));
        }
        if (listSearchMinRiverRatioLabel != null) {
            listSearchMinRiverRatioLabel.setText(getString("label.minRiverRatio"));
        }
        if (listSearchRiverWeightLabel != null) {
            listSearchRiverWeightLabel.setText(getString("label.riverWeight"));
        }
        if (listSearchYMinLabel != null) {
            listSearchYMinLabel.setText(getString("label.yMin"));
        }
        if (listSearchYMaxLabel != null) {
            listSearchYMaxLabel.setText(getString("label.yMax"));
        }
        if (listYMinField != null) {
            listYMinField.setToolTipText(getString("hint.yRange"));
        }
        if (listYMaxField != null) {
            listYMaxField.setToolTipText(getString("hint.yRange"));
        }
        if (listFastModeCheckBox != null) {
            listFastModeCheckBox.setText(getString("label.fastMode"));
        }
        if (listAllowGpuCheckBox != null) {
            listAllowGpuCheckBox.setText(getString("label.allowGpu"));
            listAllowGpuCheckBox.setToolTipText(getString("hint.allowGpuNote"));
        }
        if (listMcVersionLabel != null) {
            listMcVersionLabel.setText(getString("label.mcVersion"));
        }

        // 更新按钮文本
        if (listSearchStartButton != null) {
            listSearchStartButton.setText(getString("button.startSearch"));
        }
        if (listSearchPauseButton != null) {
            listSearchPauseButton.setText(isListSearchPaused ? getString("button.resume") : getString("button.pause"));
        }
        if (listSearchStopButton != null) {
            listSearchStopButton.setText(getString("button.stop"));
        }
        if (listSearchResetButton != null) {
            listSearchResetButton.setText(getString("button.resetList"));
        }
        if (listSearchExportButton != null) {
            listSearchExportButton.setText(getString("button.export"));
        }
        if (listSearchExportSeedListButton != null) {
            listSearchExportSeedListButton.setText(getString("button.exportSeedList"));
        }
        if (listSortByAreaButton != null) {
            listSortByAreaButton.setText(getString("button.sortByArea"));
        }
        if (listSortByDistanceButton != null) {
            listSortByDistanceButton.setText(getString("button.sortByDistance"));
        }
        if (listSearchSeedFileButton != null) {
            listSearchSeedFileButton.setText(getString("button.selectFile"));
        }

        // 更新种子文件标签
        if (listSearchSeedFileLabel != null) {
            if (selectedSeedFile != null && selectedSeedFile.exists()) {
                listSearchSeedFileLabel.setText(selectedSeedFile.getName());
            } else {
                listSearchSeedFileLabel.setText(getString("label.noFileSelected"));
            }
        }

        // 更新进度条和标签
        if (listSearchProgressBar != null && !isListSearchRunning) {
            listSearchProgressBar.setString(getString("progress.total", 0, 0, 0.0));
        }
        if (listSearchElapsedTimeLabel != null && !isListSearchRunning) {
            listSearchElapsedTimeLabel.setText(getString("elapsedTime", formatTime(0)));
        }
        if (listSearchRemainingTimeLabel != null && !isListSearchRunning) {
            listSearchRemainingTimeLabel.setText(getString("remainingTime.calculating"));
        }
        if (listSearchCurrentSeedProgressLabel != null && !isListSearchRunning) {
            listSearchCurrentSeedProgressLabel.setText(getString("currentSeed.default"));
        }

        // 更新credit文本
        if (listSearchCreditLabel != null) {
            listSearchCreditLabel.setText(buildCreditText());
        }

        // 更新右侧面板边框
        if (listSearchRightPanel != null) {
            listSearchRightPanel.setBorder(BorderFactory.createTitledBorder(getString("result.border")));
        }
    }

    // ========== 从种子列表搜索相关方法 ==========

    // 添加搜索参数监听器，检测参数变化（不包括线程数）
    private void addListSearchParameterListeners() {
        listMinRiverAreaField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                checkListSearchParameterChange();
            }

            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                checkListSearchParameterChange();
            }

            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                checkListSearchParameterChange();
            }
        });
        listMinRiverRatioField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                checkListSearchParameterChange();
            }

            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                checkListSearchParameterChange();
            }

            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                checkListSearchParameterChange();
            }
        });

        // 坐标变化监听
        listMinXField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                checkListSearchParameterChange();
            }

            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                checkListSearchParameterChange();
            }

            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                checkListSearchParameterChange();
            }
        });
        listMaxXField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                checkListSearchParameterChange();
            }

            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                checkListSearchParameterChange();
            }

            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                checkListSearchParameterChange();
            }
        });
        listMinZField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                checkListSearchParameterChange();
            }

            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                checkListSearchParameterChange();
            }

            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                checkListSearchParameterChange();
            }
        });
        listMaxZField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                checkListSearchParameterChange();
            }

            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                checkListSearchParameterChange();
            }

            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                checkListSearchParameterChange();
            }
        });
    }

    // 检查搜索参数是否变化（除了线程数）
    private void checkListSearchParameterChange() {
        if (isListSearchRunning && !isListSearchPaused) {
            return; // 运行中且未暂停，不检查
        }

        if (!isListSearchPaused) {
            return; // 未暂停，不检查
        }

        try {
            if (selectedSeedFile == null) return;
            int minArea = parseMinRiverArea(listMinRiverAreaField, isListFastMode());
            if (minArea < 0) minArea = 0;
            int minX = Integer.parseInt(listMinXField.getText().trim());
            int maxX = Integer.parseInt(listMaxXField.getText().trim());
            int minZ = Integer.parseInt(listMinZField.getText().trim());
            int maxZ = Integer.parseInt(listMaxZField.getText().trim());
            YRange yRange = parseYRangeValues(listYMinField, listYMaxField);
            boolean yChanged = yRange != null
                    && (yRange.yMin() != lastListSearchYMin || yRange.yMax() != lastListSearchYMax);

            if (minX != lastListSearchMinX || maxX != lastListSearchMaxX || minZ != lastListSearchMinZ
                    || maxZ != lastListSearchMaxZ || minArea != lastListSearchMinArea || yChanged) {
                if (yRange != null) {
                    lastListSearchYMin = yRange.yMin();
                    lastListSearchYMax = yRange.yMax();
                }
                if (listSearchRunner != null) listSearchRunner.stop();
                isListSearchRunning = false;
                isListSearchPaused = false;
                listSearchStartButton.setEnabled(true);
                listSearchPauseButton.setEnabled(false);
                listSearchPauseButton.setText(getString("button.pause"));
                listSearchStopButton.setEnabled(false);
                listSearchResetButton.setEnabled(true);
                listSearchSeedFileButton.setEnabled(true);
                listSearchThreadCountField.setEnabled(true);
                listMinRiverAreaField.setEnabled(true);
                listMinRiverRatioField.setEnabled(true);
                listRiverWeightField.setEnabled(true);
                setYRangeFieldsEnabled(true, true);
                if (listFastModeCheckBox != null) listFastModeCheckBox.setEnabled(true);
                if (listAllowGpuCheckBox != null) listAllowGpuCheckBox.setEnabled(true);
                if (listMcVersionComboBox != null) listMcVersionComboBox.setEnabled(true);
                applyListBoundFieldEnableState(true);
                listSearchResultToken.incrementAndGet();
                listSearchResultArea.setText("");
                listSearchProgressBar.setValue(0);
                listSearchProgressBar.setString(getString("progress.total", 0, 0, 0.0));
                listSearchCurrentSeedProgressLabel.setText(getString("currentSeed.default"));
                listSearchRemainingTimeLabel.setText(getString("remainingTime.reset"));
            }
        } catch (NumberFormatException e) {
            // ignore
        }
    }

    // 选择种子文件
    private void selectSeedFile() {
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle(getString("dialog.selectSeedFile"));
        fileChooser.setFileFilter(new FileNameExtensionFilter(getString("dialog.textFiles"), "txt"));

        int result = fileChooser.showOpenDialog(this);
        if (result == JFileChooser.APPROVE_OPTION) {
            selectedSeedFile = fileChooser.getSelectedFile();
            listSearchSeedFileLabel.setText(selectedSeedFile.getName());
        }
    }

    // 读取种子列表
    private List<Long> readSeedList(File file) throws IOException {
        List<Long> seeds = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) {
                    continue;
                }
                try {
                    long seed = Long.parseLong(line);
                    seeds.add(seed);
                } catch (NumberFormatException e) {
                    // 跳过无效的种子行
                    System.err.println("跳过无效的种子行: " + line);
                }
            }
        }
        return seeds;
    }

    // 列表搜索（河流多阶段，多种子顺序执行）
    private void startListSearch() {
        if (isListSearchRunning && isListSearchPaused) {
            if (listSearchRunner != null) {
                listSearchRunner.resume();
                isListSearchPaused = false;
                listSearchPauseButton.setText(getString("button.pause"));
            }
            return;
        }

        try {
            // 验证种子文件
            if (selectedSeedFile == null || !selectedSeedFile.exists()) {
                JOptionPane.showMessageDialog(this, getString("error.seedFileRequired"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                return;
            }

            // 读取种子列表
            List<Long> seeds;
            try {
                seeds = readSeedList(selectedSeedFile);
                if (seeds.isEmpty()) {
                    JOptionPane.showMessageDialog(this, getString("error.seedFileEmpty"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                    return;
                }
                // 在导入时设置进度条为 0/种子数
                final long totalSeeds = seeds.size();
                SwingUtilities.invokeLater(() -> {
                    listSearchProgressBar.setMaximum((int) totalSeeds);
                    listSearchProgressBar.setValue(0);
                    listSearchProgressBar.setString(getString("progress.seedsDone", 0, totalSeeds));
                    listSearchCurrentSeedProgressLabel.setText(getString("currentSeed.default"));
                });
            } catch (IOException e) {
                JOptionPane.showMessageDialog(this, getString("error.seedFileReadFailed", e.getMessage()), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                return;
            }

            // 验证线程数
            String threadText = listSearchThreadCountField.getText().trim();
            double threadDouble;
            try {
                threadDouble = Double.parseDouble(threadText);
                if (threadDouble != Math.floor(threadDouble)) {
                    JOptionPane.showMessageDialog(this, getString("error.threadCountMustBeInteger"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                    return;
                }
            } catch (NumberFormatException e) {
                JOptionPane.showMessageDialog(this, getString("error.threadCountFormatError"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                return;
            }

            int threadCount = (int) threadDouble;
            if (threadCount < 1) {
                JOptionPane.showMessageDialog(this, getString("error.threadCountRequired"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                return;
            }

            // 检查线程数是否超过CPU核数
            int cpuThreads = Runtime.getRuntime().availableProcessors();
            if (threadCount > cpuThreads) {
                int result = JOptionPane.showConfirmDialog(
                        this,
                        getString("error.threadCountExceedsCPU", cpuThreads, cpuThreads),
                        getString("prompt.adjustThreadCount"),
                        JOptionPane.YES_NO_OPTION,
                        JOptionPane.QUESTION_MESSAGE
                );
                if (result == JOptionPane.YES_OPTION) {
                    threadCount = cpuThreads;
                    listSearchThreadCountField.setText(String.valueOf(cpuThreads));
                } else {
                    return;
                }
            }

            boolean fastMode = isListFastMode();
            int minArea = parseMinRiverArea(listMinRiverAreaField, fastMode);
            if (minArea < 0) {
                JOptionPane.showMessageDialog(this, getString("error.minRiverAreaInvalid"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                return;
            }

            float riverWeight = parseRiverWeight(listRiverWeightField);
            if (riverWeight < 0) {
                JOptionPane.showMessageDialog(this, getString("error.riverWeightInvalid"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                return;
            }

            // 精采样层范围（B1）：所有种子共用同一范围
            YRange yRange = readAndValidateYRange(listYMinField, listYMaxField);
            if (yRange == null) {
                return;
            }

            // 验证XZ坐标
            String minXText = listMinXField.getText().trim();
            String maxXText = listMaxXField.getText().trim();
            String minZText = listMinZField.getText().trim();
            String maxZText = listMaxZField.getText().trim();

            // 检查是否为整数
            double minXDouble, maxXDouble, minZDouble, maxZDouble;
            try {
                minXDouble = Double.parseDouble(minXText);
                if (minXDouble != Math.floor(minXDouble)) {
                    JOptionPane.showMessageDialog(this, getString("error.minXMustBeInteger"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                    listMinXField.setText(String.valueOf(DEFAULT_LIST_MIN_X));
                    return;
                }
            } catch (NumberFormatException e) {
                JOptionPane.showMessageDialog(this, getString("error.minXFormatError"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                listMinXField.setText(String.valueOf(DEFAULT_LIST_MIN_X));
                return;
            }

            try {
                maxXDouble = Double.parseDouble(maxXText);
                if (maxXDouble != Math.floor(maxXDouble)) {
                    JOptionPane.showMessageDialog(this, getString("error.maxXMustBeInteger"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                    listMaxXField.setText(String.valueOf(DEFAULT_LIST_MAX_X));
                    return;
                }
            } catch (NumberFormatException e) {
                JOptionPane.showMessageDialog(this, getString("error.maxXFormatError"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                listMaxXField.setText(String.valueOf(DEFAULT_LIST_MAX_X));
                return;
            }

            try {
                minZDouble = Double.parseDouble(minZText);
                if (minZDouble != Math.floor(minZDouble)) {
                    JOptionPane.showMessageDialog(this, getString("error.minZMustBeInteger"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                    listMinZField.setText(String.valueOf(DEFAULT_LIST_MIN_Z));
                    return;
                }
            } catch (NumberFormatException e) {
                JOptionPane.showMessageDialog(this, getString("error.minZFormatError"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                listMinZField.setText(String.valueOf(DEFAULT_LIST_MIN_Z));
                return;
            }

            try {
                maxZDouble = Double.parseDouble(maxZText);
                if (maxZDouble != Math.floor(maxZDouble)) {
                    JOptionPane.showMessageDialog(this, getString("error.maxZMustBeInteger"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                    listMaxZField.setText(String.valueOf(DEFAULT_LIST_MAX_Z));
                    return;
                }
            } catch (NumberFormatException e) {
                JOptionPane.showMessageDialog(this, getString("error.maxZFormatError"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                listMaxZField.setText(String.valueOf(DEFAULT_LIST_MAX_Z));
                return;
            }

            int minX = (int) minXDouble;
            int maxX = (int) maxXDouble;
            int minZ = (int) minZDouble;
            int maxZ = (int) maxZDouble;

            if (minX >= maxX) {
                JOptionPane.showMessageDialog(this, getString("error.minXGreaterThanMaxX"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                return;
            }

            if (minZ >= maxZ) {
                JOptionPane.showMessageDialog(this, getString("error.minZGreaterThanMaxZ"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                return;
            }

            long listSearchArea = (long) (maxX - minX + 1) * (maxZ - minZ + 1);
            if (listSearchArea > LowYDripstoneCaveSearchRunner.MAX_SEARCH_AREA_BLOCKS) {
                JOptionPane.showMessageDialog(this, getString("error.searchAreaTooLarge"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                return;
            }
            int listSearchMinX = minX - LowYDripstoneCaveSearchRunner.RING_OUTER;
            int listSearchMaxX = maxX + LowYDripstoneCaveSearchRunner.RING_OUTER;
            int listSearchMinZ = minZ - LowYDripstoneCaveSearchRunner.RING_OUTER;
            int listSearchMaxZ = maxZ + LowYDripstoneCaveSearchRunner.RING_OUTER;
            int listPhase1Step = fastMode
                ? LowYDripstoneCaveSearchRunner.PHASE1_GRID_STEP_FAST
                : LowYDripstoneCaveSearchRunner.PHASE1_GRID_STEP_PRECISE;
            int listBaseX1 = (listSearchMinX / listPhase1Step) * listPhase1Step;
            int listBaseZ1 = (listSearchMinZ / listPhase1Step) * listPhase1Step;
            long listWidthSteps1 = (listSearchMaxX - listBaseX1) / listPhase1Step + 1;
            long listHeightSteps1 = (listSearchMaxZ - listBaseZ1) / listPhase1Step + 1;
            long listTotalGrid = listWidthSteps1 * listHeightSteps1;
            if (listTotalGrid > LowYDripstoneCaveSearchRunner.MAX_SEARCH_AREA_BLOCKS) {
                JOptionPane.showMessageDialog(this, getString("error.searchAreaTooLarge"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                return;
            }

            lastListSearchMinX = minX;
            lastListSearchMaxX = maxX;
            lastListSearchMinZ = minZ;
            lastListSearchMaxZ = maxZ;
            lastListSearchMinArea = minArea;
            lastListSearchThreadCount = threadCount;
            lastListSearchYMin = yRange.yMin();
            lastListSearchYMax = yRange.yMax();

            isListSearchRunning = true;
            isListSearchPaused = false;
            listSearchStartButton.setEnabled(false);
            listSearchPauseButton.setEnabled(true);
            listSearchPauseButton.setText(getString("button.pause"));
            listSearchStopButton.setEnabled(true);
            listSearchResetButton.setEnabled(false);
            listSearchSeedFileButton.setEnabled(false);
            listSearchThreadCountField.setEnabled(false);
            listMinRiverAreaField.setEnabled(false);
            listMinRiverRatioField.setEnabled(false);
            listRiverWeightField.setEnabled(false);
            setYRangeFieldsEnabled(false, true);
            if (listFastModeCheckBox != null) listFastModeCheckBox.setEnabled(false);
            if (listAllowGpuCheckBox != null) listAllowGpuCheckBox.setEnabled(false);
            if (listMcVersionComboBox != null) listMcVersionComboBox.setEnabled(false);
            applyListBoundFieldEnableState(false);
            final long listResultToken = listSearchResultToken.incrementAndGet();
            listSearchResultArea.setText("");
            listSearchProgressBar.setMaximum((int) seeds.size());
            listSearchProgressBar.setValue(0);
            listSearchProgressBar.setString(getString("progress.seedsDone", 0, seeds.size()));
            listSearchCurrentSeedProgressLabel.setText(getString("currentSeed.default"));
            listSearchElapsedTimeLabel.setText(getString("elapsedTime", formatTime(0)));
            listSearchRemainingTimeLabel.setText(getString("remainingTime.calculating"));

            seedResults.clear();

            final int finalMinArea = minArea;
            final float finalRiverWeight = riverWeight;
            final int finalYMin = yRange.yMin();
            final int finalYMax = yRange.yMax();
            final int finalThreadCount = threadCount;
            final boolean finalFastMode = fastMode;
            final String finalMcVersion = selectedMcVersion(listMcVersionComboBox);
            final long totalSeeds = seeds.size();
            final long startTime = System.currentTimeMillis();
            // 暂停时间跟踪
            final long[] pausedTimeRef = {0}; // 累计暂停时间
            final long[] pauseStartTimeRef = {0}; // 暂停开始时间

            // 启动进度监控线程，定期更新时间显示
            Thread progressMonitorThread = new Thread(() -> {
                while (isListSearchRunning) {
                    try {
                        Thread.sleep(100); // 每100ms更新一次

                        // 更新暂停时间跟踪
                        if (isListSearchPaused) {
                            // 记录暂停开始时间
                            if (pauseStartTimeRef[0] == 0) {
                                pauseStartTimeRef[0] = System.currentTimeMillis();
                            }
                        } else {
                            // 如果从暂停恢复，累计暂停时间
                            if (pauseStartTimeRef[0] > 0) {
                                pausedTimeRef[0] += System.currentTimeMillis() - pauseStartTimeRef[0];
                                pauseStartTimeRef[0] = 0;
                            }
                        }

                        // 计算实际已用时间（排除暂停时间）
                        long currentPausedTime = pausedTimeRef[0];
                        if (pauseStartTimeRef[0] > 0) {
                            // 如果当前正在暂停，也要计入当前暂停时间
                            currentPausedTime += System.currentTimeMillis() - pauseStartTimeRef[0];
                        }
                        final long elapsedMs = System.currentTimeMillis() - startTime - currentPausedTime;

                        // 获取当前完成的种子数（需要从UI获取或使用共享变量）
                        SwingUtilities.invokeLater(() -> {
                            if (listResultToken != listSearchResultToken.get()) {
                                return;
                            }
                            int currentProgress = listSearchProgressBar.getValue();
                            if (currentProgress > 0 && currentProgress < totalSeeds) {
                                if (isListSearchPaused) {
                                    listSearchElapsedTimeLabel.setText(getString("elapsedTime", formatTime(elapsedMs)));
                                    listSearchRemainingTimeLabel.setText(getString("remainingTime.paused"));
                                    return;
                                }
                                final long remainingMs = elapsedMs > 0 ? (elapsedMs * (totalSeeds - currentProgress) / currentProgress) : 0;
                                listSearchElapsedTimeLabel.setText(getString("elapsedTime", formatTime(elapsedMs)));
                                if (remainingMs > 0) {
                                    listSearchRemainingTimeLabel.setText(getString("remainingTime", formatTime(remainingMs)));
                                } else {
                                    listSearchRemainingTimeLabel.setText(getString("remainingTime.calculating"));
                                }
                            }
                        });
                    } catch (InterruptedException e) {
                        break;
                    }
                }
            });
            progressMonitorThread.setDaemon(true);
            progressMonitorThread.start();

            new Thread(() -> {
                final int[] processedSeedsRef = {0};
                final long[] lastProgressUpdate = {0};
                final long PROGRESS_INTERVAL_MS = 100;

                for (int seedIndex = 0; seedIndex < seeds.size(); seedIndex++) {
                    if (!isListSearchRunning) break;

                    final long seed = seeds.get(seedIndex);
                    final int currentSeedIndex = seedIndex + 1;
                    lastProgressUpdate[0] = 0;
                    seedResults.put(seed, new ArrayList<>());

                    listSearchRunner = new LowYDripstoneCaveSearchRunner();
                    final long currentSeed = seed;
                    Consumer<String> seedResultCallback = result -> {
                        if (result == null || result.isEmpty()) {
                            return;
                        }
                        List<String> lines = seedResults.get(currentSeed);
                        for (String line : result.split("\n", -1)) {
                            if (!line.isEmpty()) {
                                lines.add(line);
                            }
                        }
                    };
                    Consumer<LowYDripstoneCaveSearchRunner.ProgressInfo> seedProgressCallback = info -> {
                        if (info.done()) return;
                        if (listResultToken != listSearchResultToken.get()) return;
                        if (isListSearchPaused && info.nativePauseSettled()) {
                            return;
                        }
                        long now = System.currentTimeMillis();
                        if (now - lastProgressUpdate[0] < PROGRESS_INTERVAL_MS) return;
                        lastProgressUpdate[0] = now;
                        final long proc = info.processed();
                        final long tot = info.total();
                        final double pct = tot > 0 ? Math.min(100.0, proc * 100.0 / tot) : 0;
                        final int phase = info.phase();
                        SwingUtilities.invokeLater(() -> {
                            if (listResultToken != listSearchResultToken.get()) {
                                return;
                            }
                            if (isListSearchRunning) {
                                String key = (phase == 2 || phase == -1) ? "currentSeed.stage2" : "currentSeed.stage1";
                                listSearchCurrentSeedProgressLabel.setText(
                                        getString(key, currentSeedIndex, totalSeeds, proc, tot, pct));
                            }
                        });
                    };

                    listSearchRunner.runRiverSearchBlocking(seed, minX, maxX, minZ, maxZ, finalMinArea,
                            finalRiverWeight, finalYMin, finalYMax, finalThreadCount, finalFastMode, finalMcVersion,
                            finalFastMode ? LowYDripstoneCaveSearchRunner.SEARCH_MODE_FAST : LowYDripstoneCaveSearchRunner.SEARCH_MODE_PRECISE,
                            listAllowGpuCheckBox != null && listAllowGpuCheckBox.isSelected(),
                            seedProgressCallback, seedResultCallback);

                    while (listSearchRunner.isRunning() && isListSearchRunning) {
                        while (isListSearchPaused && isListSearchRunning) {
                            try {
                                Thread.sleep(100);
                            } catch (InterruptedException e) {
                                Thread.currentThread().interrupt();
                                return;
                            }
                        }
                        if (!isListSearchRunning) break;
                        try {
                            Thread.sleep(100);
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                            break;
                        }
                    }

                    if (!isListSearchRunning) break;

                    processedSeedsRef[0]++;
                    final int completedSeeds = processedSeedsRef[0];
                    SwingUtilities.invokeLater(() -> {
                        if (listResultToken != listSearchResultToken.get()) {
                            return;
                        }
                        listSearchProgressBar.setValue(completedSeeds);
                        listSearchProgressBar.setString(getString("progress.seedsDone", completedSeeds, totalSeeds));
                    });

                    List<String> results = seedResults.get(seed);
                    if (!results.isEmpty()) {
                        SwingUtilities.invokeLater(() -> {
                            if (listResultToken != listSearchResultToken.get()) {
                                return;
                            }
//                            if (listSearchResultArea.getDocument().getLength() > 0) {
//                                listSearchResultArea.append("\n");
//                            }
                            listSearchResultArea.append(seed + "\n");
                            for (String result : results) {
                                listSearchResultArea.append(result + "\n");
                            }
                            listSearchResultArea.setCaretPosition(listSearchResultArea.getDocument().getLength());
                        });
                    }
                }

                // 若已停止：保持界面停留在“正常显示”的最后一帧，不进入“已完成”状态
                if (!isListSearchRunning) {
                    return;
                }

                // 所有种子处理完成
                // 计算最终已用时间（排除暂停时间）
                long finalPausedTime = pausedTimeRef[0];
                if (pauseStartTimeRef[0] > 0) {
                    // 如果结束时还在暂停，也要计入当前暂停时间
                    finalPausedTime += System.currentTimeMillis() - pauseStartTimeRef[0];
                }
                final long finalElapsedMs = System.currentTimeMillis() - startTime - finalPausedTime;
                SwingUtilities.invokeLater(() -> {
                    if (listResultToken != listSearchResultToken.get()) {
                        return;
                    }
                    listSearchResultToken.incrementAndGet();
                    isListSearchRunning = false;
                    isListSearchPaused = false;
                    listSearchStartButton.setEnabled(true);
                    listSearchPauseButton.setEnabled(false);
                    listSearchPauseButton.setText(getString("button.pause"));
                    listSearchStopButton.setEnabled(false);
                    listSearchResetButton.setEnabled(true);
                    listSearchSeedFileButton.setEnabled(true);
                    listSearchThreadCountField.setEnabled(true);
                    listMinRiverAreaField.setEnabled(true);
                    listMinRiverRatioField.setEnabled(true);
                    listRiverWeightField.setEnabled(true);
                    setYRangeFieldsEnabled(true, true);
                    if (listFastModeCheckBox != null) listFastModeCheckBox.setEnabled(true);
                    if (listAllowGpuCheckBox != null) listAllowGpuCheckBox.setEnabled(true);
                    if (listMcVersionComboBox != null) listMcVersionComboBox.setEnabled(true);
                    applyListBoundFieldEnableState(true);
                    listSearchProgressBar.setValue((int) totalSeeds);
                    listSearchProgressBar.setString(getString("progress.seedsDone", totalSeeds, totalSeeds));
                    listSearchCurrentSeedProgressLabel.setText(getString("currentSeed.complete"));
                    listSearchElapsedTimeLabel.setText(getString("elapsedTime", formatTime(finalElapsedMs)));
                    listSearchRemainingTimeLabel.setText(getString("remainingTime.completed"));
                });
            }).start();

        } catch (NumberFormatException e) {
            JOptionPane.showMessageDialog(this, getString("error.invalidNumber"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
        }
    }

    private void toggleListSearchPause() {
        if (listSearchRunner == null || !isListSearchRunning) return;
        if (isListSearchPaused) {
            listSearchRunner.resume();
            isListSearchPaused = false;
            listSearchPauseButton.setText(getString("button.pause"));
        } else {
            listSearchRunner.pause();
            isListSearchPaused = true;
            listSearchPauseButton.setText(getString("button.resume"));
        }
        listSearchThreadCountField.setEnabled(false);
    }

    private void stopListSearch() {
        if (listSearchRunner != null) {
            listSearchRunner.stop();
        }
        listSearchResultToken.incrementAndGet();
        isListSearchRunning = false;
        isListSearchPaused = false;
        listSearchStartButton.setEnabled(true);
        listSearchPauseButton.setEnabled(false);
        listSearchPauseButton.setText(getString("button.pause"));
        listSearchStopButton.setEnabled(false);
        listSearchResetButton.setEnabled(true);
        listSearchSeedFileButton.setEnabled(true);
        listSearchThreadCountField.setEnabled(true);
        listMinRiverAreaField.setEnabled(true);
        listMinRiverRatioField.setEnabled(true);
        listRiverWeightField.setEnabled(true);
        setYRangeFieldsEnabled(true, true);
        if (listFastModeCheckBox != null) listFastModeCheckBox.setEnabled(true);
        if (listAllowGpuCheckBox != null) listAllowGpuCheckBox.setEnabled(true);
        if (listMcVersionComboBox != null) listMcVersionComboBox.setEnabled(true);
        applyListBoundFieldEnableState(true);
        listSearchRemainingTimeLabel.setText(getString("remainingTime.stopped"));
    }

    private void resetListSearchToDefaults() {
        applyListSearchBounds(DEFAULT_LIST_MIN_X, DEFAULT_LIST_MAX_X, DEFAULT_LIST_MIN_Z, DEFAULT_LIST_MAX_Z);
    }

    private void applyListSearchBounds(int minX, int maxX, int minZ, int maxZ) {
        long side = (long) maxX - minX + 1;
        if (listSquareSideCheckBox != null) {
            listSquareSideCheckBox.setSelected(true);
        }
        if (listSquareSideField != null) {
            listSquareSideUpdating = true;
            listSquareSideField.setText(String.valueOf(side));
            listSquareSideUpdating = false;
        }
        listMinXField.setText(String.valueOf(minX));
        listMaxXField.setText(String.valueOf(maxX));
        listMinZField.setText(String.valueOf(minZ));
        listMaxZField.setText(String.valueOf(maxZ));
        applyListBoundFieldEnableState(!isListSearchRunning);
        applyListSquareSideToBounds();
    }

    // 解析结果文本，返回种子与结果行（s=total 占比 cave river）的映射
    private Map<Long, List<ListRiverResult>> parseListResults() {
        Map<Long, List<ListRiverResult>> parsedResults = new HashMap<>();
        String text = listSearchResultArea.getText().trim();
        if (text.isEmpty()) return parsedResults;
        String[] lines = text.split("\n");
        Long currentSeed = null;
        for (String line : lines) {
            line = line.trim();
            if (line.isEmpty()) continue;
            try {
                long seed = Long.parseLong(line);
                currentSeed = seed;
                parsedResults.putIfAbsent(seed, new ArrayList<>());
            } catch (NumberFormatException e) {
                if (currentSeed != null && line.startsWith("/tp ")) {
                    String[] parts = line.split("\\s+");
                    if (parts.length >= 5) {
                        try {
                            int x = Integer.parseInt(parts[1]);
                            int z = Integer.parseInt(parts[3]);
                            int area = parseAreaFromResultLine(line);
                            if (area >= 0) {
                                parsedResults.get(currentSeed).add(new ListRiverResult(x, z, area, line));
                            }
                        } catch (NumberFormatException ex) { /* skip */ }
                    }
                }
            }
        }
        return parsedResults;
    }

    private static class ListRiverResult {
        final int x, z, area;
        final String originalLine;

        ListRiverResult(int x, int z, int area, String originalLine) {
            this.x = x;
            this.z = z;
            this.area = area;
            this.originalLine = originalLine;
        }

        double distanceSquared() {
            return (double) x * x + (double) z * z;
        }
    }

    private void sortListByArea() {
        Map<Long, List<ListRiverResult>> parsed = parseListResults();
        if (parsed.isEmpty()) return;
        List<Map.Entry<Long, Integer>> byMaxArea = new ArrayList<>();
        for (Map.Entry<Long, List<ListRiverResult>> e : parsed.entrySet()) {
            int maxArea = e.getValue().stream().mapToInt(r -> r.area).max().orElse(0);
            byMaxArea.add(new java.util.AbstractMap.SimpleEntry<>(e.getKey(), maxArea));
        }
        byMaxArea.sort((a, b) -> Integer.compare(b.getValue(), a.getValue()));
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<Long, Integer> e : byMaxArea) {
            sb.append(e.getKey()).append("\n");
            for (ListRiverResult r : parsed.get(e.getKey())) sb.append(r.originalLine).append("\n");
        }
        listSearchResultArea.setText(sb.toString());
    }

    private void sortListByDistance() {
        Map<Long, List<ListRiverResult>> parsed = parseListResults();
        if (parsed.isEmpty()) return;
        List<Map.Entry<Long, Double>> byMinDist = new ArrayList<>();
        for (Map.Entry<Long, List<ListRiverResult>> e : parsed.entrySet()) {
            double minD = e.getValue().stream().mapToDouble(ListRiverResult::distanceSquared).min().orElse(0);
            byMinDist.add(new java.util.AbstractMap.SimpleEntry<>(e.getKey(), minD));
        }
        byMinDist.sort((a, b) -> Double.compare(a.getValue(), b.getValue()));
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<Long, Double> e : byMinDist) {
            sb.append(e.getKey()).append("\n");
            for (ListRiverResult r : parsed.get(e.getKey())) sb.append(r.originalLine).append("\n");
        }
        listSearchResultArea.setText(sb.toString());
    }

    private void exportListSearchResults() {
        if (listSearchResultArea.getText().trim().isEmpty()) {
            JOptionPane.showMessageDialog(this, getString("error.noResultsToExport"), getString("prompt.information"), JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle(getString("dialog.exportResults"));
        fileChooser.setFileFilter(new FileNameExtensionFilter(getString("dialog.textFiles"), "txt"));
        fileChooser.setSelectedFile(new File(getString("file.searchOutput")));

        int result = fileChooser.showSaveDialog(this);
        if (result == JFileChooser.APPROVE_OPTION) {
            File file = fileChooser.getSelectedFile();
            try (PrintWriter writer = new PrintWriter(new FileWriter(file))) {
                writer.print("# model=" + modelTag(true) + "\n");
                writer.print(listSearchResultArea.getText());
                JOptionPane.showMessageDialog(this, getString("success.export"), getString("prompt.success"), JOptionPane.INFORMATION_MESSAGE);
            } catch (IOException e) {
                JOptionPane.showMessageDialog(this, getString("error.exportFailed", e.getMessage()), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    // 导出种子列表（不含/tp坐标）
    private void exportSeedList() {
        if (listSearchResultArea.getText().trim().isEmpty()) {
            JOptionPane.showMessageDialog(this, getString("error.noResultsToExport"), getString("prompt.information"), JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        // 解析结果，提取所有种子
        String text = listSearchResultArea.getText().trim();
        String[] lines = text.split("\n");
        List<Long> seeds = new ArrayList<>();

        for (String line : lines) {
            line = line.trim();
            if (line.isEmpty()) {
                continue;
            }
            // 跳过/tp开头的坐标行
            if (line.startsWith("/tp ")) {
                continue;
            }
            // 尝试解析为种子
            try {
                long seed = Long.parseLong(line);
                if (!seeds.contains(seed)) {
                    seeds.add(seed);
                }
            } catch (NumberFormatException e) {
                // 忽略无效行
            }
        }

        if (seeds.isEmpty()) {
            JOptionPane.showMessageDialog(this, getString("error.noSeedsFound"), getString("prompt.information"), JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle(getString("dialog.exportSeedList"));
        fileChooser.setFileFilter(new FileNameExtensionFilter(getString("dialog.textFiles"), "txt"));
        fileChooser.setSelectedFile(new File(getString("file.seedList")));

        int result = fileChooser.showSaveDialog(this);
        if (result == JFileChooser.APPROVE_OPTION) {
            File file = fileChooser.getSelectedFile();
            try (PrintWriter writer = new PrintWriter(new FileWriter(file))) {
                for (Long seed : seeds) {
                    writer.println(seed);
                }
                JOptionPane.showMessageDialog(this, getString("success.exportSeeds", seeds.size()), getString("prompt.success"), JOptionPane.INFORMATION_MESSAGE);
            } catch (IOException e) {
                JOptionPane.showMessageDialog(this, getString("error.exportFailed", e.getMessage()), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception e) {
                e.printStackTrace();
            }
            new LowYDripstoneCaveFinderFrame().setVisible(true);
        });
    }
}

