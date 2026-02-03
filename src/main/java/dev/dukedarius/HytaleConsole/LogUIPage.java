package dev.dukedarius.HytaleConsole;

import com.hypixel.hytale.codec.KeyedCodec;
import com.hypixel.hytale.codec.builder.BuilderCodec;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.protocol.packets.interface_.CustomPageLifetime;
import com.hypixel.hytale.protocol.packets.interface_.CustomUIEventBindingType;
import com.hypixel.hytale.server.core.entity.entities.player.pages.InteractiveCustomUIPage;
import com.hypixel.hytale.server.core.ui.DropdownEntryInfo;
import com.hypixel.hytale.server.core.ui.builder.UICommandBuilder;
import com.hypixel.hytale.server.core.ui.builder.EventData;
import com.hypixel.hytale.server.core.ui.builder.UIEventBuilder;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.LinkedHashSet;
import java.util.List;

public class LogUIPage extends InteractiveCustomUIPage<LogUIPage.LogUIEventData> {
    private static final String LAYOUT = "Pages/HytaleConsole_Logs.ui";
    private static final String SEL_LOG_BOX = "#LogBox";
    private static final String ROW_UI = "Pages/HytaleConsole_LogRow.ui";
    private static final String SEL_MIN_LEVEL_FILTER_INPUT = "#MinLevelFilter";
    private static final String SEL_LOGGER_FILTER_INPUT = "#LoggerFilter";
    private static final String SEL_TEXT_FILTER_INPUT = "#LogTextFilter";
    private static final String SEL_SELECTED_LINE_INPUT = "#SelectedLine";
    private static final String SEL_CLEAR_SELECTION_BUTTON = "#ClearSelectionButton";
    private final LogUIManager manager;
    private final long createdAtMs = System.currentTimeMillis();
    @Nonnull
    private String loggerFilter = LogUIManager.FILTER_ALL;
    @Nonnull
    private String minLevelFilter = LogUIManager.FILTER_ALL;
    @Nonnull
    private String textFilter = "";
    @Nonnull
    private final LinkedHashSet<String> selectedLines = new LinkedHashSet<>();

    public LogUIPage(@Nonnull PlayerRef playerRef, @Nonnull LogUIManager manager) {
        super(playerRef, CustomPageLifetime.CanDismissOrCloseThroughInteraction, LogUIEventData.CODEC);
        this.manager = manager;
    }

    @Override
    public void onDismiss(@Nonnull Ref<EntityStore> ref, @Nonnull Store<EntityStore> store) {
        manager.pageDismissed(this);
    }

    @Override
    public void build(
            @Nonnull Ref<EntityStore> ref,
            @Nonnull UICommandBuilder commandBuilder,
            @Nonnull UIEventBuilder eventBuilder,
            @Nonnull Store<EntityStore> store
    ) {
        // Build the initial UI in a single command sequence so we don't send updates
        // that reference elements before the layout has been appended on the client.
        commandBuilder.append(LAYOUT);

        // Initialize dropdown options/values.
        commandBuilder.set(SEL_LOGGER_FILTER_INPUT + ".Entries", manager.getLoggerFilterEntriesSnapshot());
        commandBuilder.set(SEL_MIN_LEVEL_FILTER_INPUT + ".Entries", manager.getMinLevelEntriesSnapshot());
        commandBuilder.set(SEL_LOGGER_FILTER_INPUT + ".Value", loggerFilter);
        commandBuilder.set(SEL_MIN_LEVEL_FILTER_INPUT + ".Value", minLevelFilter);
        commandBuilder.set(SEL_TEXT_FILTER_INPUT + ".Value", textFilter);
        commandBuilder.set(SEL_SELECTED_LINE_INPUT + ".Value", buildSelectedLinesText());

        // Initialize the log rows.
        commandBuilder.clear(SEL_LOG_BOX);
        java.util.List<LogRow> rows = manager.getRowSnapshot(loggerFilter, minLevelFilter, textFilter);
        for (int i = 0; i < rows.size(); i++) {
            LogRow row = rows.get(i);
            commandBuilder.append(SEL_LOG_BOX, ROW_UI);
            String rowSelector = SEL_LOG_BOX + "[" + i + "]";
            String selector = rowSelector + " ";
            commandBuilder.set(selector + "#RowPrefix.Text", row.prefix);
            commandBuilder.set(selector + "#RowLogger.Text", row.logger);
            commandBuilder.set(selector + "#RowSuffix.Text", row.suffix);
            commandBuilder.set(selector + "#RowPrefix.Style.TextColor", row.colorHex);
            commandBuilder.set(selector + "#RowSuffix.Style.TextColor", row.colorHex);
            bindRowEvent(eventBuilder, rowSelector, row);
        }

        // Event bindings.
        bindStaticEvents(eventBuilder);
    }

    public void updateRows(@Nonnull java.util.List<LogRow> rows) {
        UICommandBuilder b = new UICommandBuilder();
        UIEventBuilder eventBuilder = new UIEventBuilder();
        b.clear(SEL_LOG_BOX);
        for (int i = 0; i < rows.size(); i++) {
            LogRow row = rows.get(i);
            b.append(SEL_LOG_BOX, ROW_UI);
            String rowSelector = SEL_LOG_BOX + "[" + i + "]";
            String selector = rowSelector + " ";
            b.set(selector + "#RowPrefix.Text", row.prefix);
            b.set(selector + "#RowLogger.Text", row.logger);
            b.set(selector + "#RowSuffix.Text", row.suffix);
            b.set(selector + "#RowPrefix.Style.TextColor", row.colorHex);
            b.set(selector + "#RowSuffix.Style.TextColor", row.colorHex);
            bindRowEvent(eventBuilder, rowSelector, row);
        }
        bindStaticEvents(eventBuilder);
        this.sendUpdate(b, eventBuilder, false);
    }
    public void updateFilterOptions(
            @Nonnull List<DropdownEntryInfo> loggerEntries,
            @Nonnull List<DropdownEntryInfo> minLevelEntries,
            @Nullable String selectedLogger,
            @Nullable String selectedMinLevel,
            @Nullable String textFilter
    ) {
        UICommandBuilder b = new UICommandBuilder();
        b.set(SEL_LOGGER_FILTER_INPUT + ".Entries", loggerEntries);
        b.set(SEL_MIN_LEVEL_FILTER_INPUT + ".Entries", minLevelEntries);
        String loggerValue = selectedLogger != null ? selectedLogger : LogUIManager.FILTER_ALL;
        String minLevelValue = selectedMinLevel != null ? selectedMinLevel : LogUIManager.FILTER_ALL;
        b.set(SEL_LOGGER_FILTER_INPUT + ".Value", loggerValue);
        b.set(SEL_MIN_LEVEL_FILTER_INPUT + ".Value", minLevelValue);
        if (textFilter != null) {
            b.set(SEL_TEXT_FILTER_INPUT + ".Value", textFilter);
        }
        this.sendUpdate(b, null, false);
    }

    @Nonnull
    public String getLoggerFilter() {
        return loggerFilter;
    }

    public void setLoggerFilter(@Nonnull String loggerFilter) {
        this.loggerFilter = loggerFilter;
    }

    @Nonnull
    public String getTextFilter() {
        return textFilter;
    }
    @Nonnull
    public String getMinLevelFilter() {
        return minLevelFilter;
    }

    public void setMinLevelFilter(@Nonnull String minLevelFilter) {
        this.minLevelFilter = minLevelFilter;
    }

    public void setTextFilter(@Nonnull String textFilter) {
        this.textFilter = textFilter;
    }

    @Override
    public void handleDataEvent(@Nonnull Ref<EntityStore> ref, @Nonnull Store<EntityStore> store, @Nonnull LogUIEventData data) {
        if (data.loggerFilter != null) {
            manager.onFilterChanged(this, data.loggerFilter);
        }
        if (data.minLevelFilter != null) {
            manager.onMinLevelFilterChanged(this, data.minLevelFilter);
        }
        if (data.textFilter != null) {
            manager.onTextFilterChanged(this, data.textFilter);
        }
        if (data.selectedLine != null) {
            toggleSelectedLine(data.selectedLine);
            updateSelectedLinesUI();
        }
        if (data.clearSelection != null) {
            selectedLines.clear();
            updateSelectedLinesUI();
        }
    }

    private void bindStaticEvents(@Nonnull UIEventBuilder eventBuilder) {
        eventBuilder.addEventBinding(
                CustomUIEventBindingType.ValueChanged,
                SEL_MIN_LEVEL_FILTER_INPUT,
                EventData.of(LogUIEventData.KEY_MIN_LEVEL_FILTER, SEL_MIN_LEVEL_FILTER_INPUT + ".Value"),
                false
        );
        eventBuilder.addEventBinding(
                CustomUIEventBindingType.ValueChanged,
                SEL_LOGGER_FILTER_INPUT,
                EventData.of(LogUIEventData.KEY_LOGGER_FILTER, SEL_LOGGER_FILTER_INPUT + ".Value"),
                false
        );
        eventBuilder.addEventBinding(
                CustomUIEventBindingType.ValueChanged,
                SEL_TEXT_FILTER_INPUT,
                EventData.of(LogUIEventData.KEY_TEXT_FILTER, SEL_TEXT_FILTER_INPUT + ".Value"),
                false
        );
        eventBuilder.addEventBinding(
                CustomUIEventBindingType.Activating,
                SEL_CLEAR_SELECTION_BUTTON,
                EventData.of(LogUIEventData.KEY_CLEAR_SELECTION, "true"),
                false
        );
    }

    private void bindRowEvent(@Nonnull UIEventBuilder eventBuilder, @Nonnull String rowSelector, @Nonnull LogRow row) {
        String fullText = row.prefix + row.logger + row.suffix;
        eventBuilder.addEventBinding(
                CustomUIEventBindingType.Activating,
                rowSelector,
                new EventData().append(LogUIEventData.KEY_SELECTED_LINE, fullText),
                false
        );
    }

    private void toggleSelectedLine(@Nonnull String line) {
        if (!selectedLines.add(line)) {
            selectedLines.remove(line);
        }
    }

    private void updateSelectedLinesUI() {
        UICommandBuilder b = new UICommandBuilder();
        b.set(SEL_SELECTED_LINE_INPUT + ".Value", buildSelectedLinesText());
        this.sendUpdate(b, null, false);
    }

    private String buildSelectedLinesText() {
        if (selectedLines.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        int count = 0;
        int limitLines = 200;
        int limitChars = 20000;
        for (String line : selectedLines) {
            if (count > 0) {
                sb.append('\n');
            }
            if (sb.length() + line.length() > limitChars || count >= limitLines) {
                sb.append("... (selection truncated)");
                break;
            }
            sb.append(line);
            count++;
        }
        return sb.toString();
    }

    static final class LogUIEventData {
        static final String KEY_LOGGER_FILTER = "@LoggerFilter";
        static final String KEY_MIN_LEVEL_FILTER = "@MinLevelFilter";
        static final String KEY_TEXT_FILTER = "@TextFilter";
        static final String KEY_SELECTED_LINE = "SelectedLine";
        static final String KEY_CLEAR_SELECTION = "ClearSelection";
        static final BuilderCodec<LogUIEventData> CODEC = BuilderCodec.builder(LogUIEventData.class, LogUIEventData::new)
                .addField(new KeyedCodec<>(KEY_LOGGER_FILTER, BuilderCodec.STRING), (o, i) -> o.loggerFilter = i, o -> o.loggerFilter)
                .addField(new KeyedCodec<>(KEY_MIN_LEVEL_FILTER, BuilderCodec.STRING), (o, i) -> o.minLevelFilter = i, o -> o.minLevelFilter)
                .addField(new KeyedCodec<>(KEY_TEXT_FILTER, BuilderCodec.STRING), (o, i) -> o.textFilter = i, o -> o.textFilter)
                .addField(new KeyedCodec<>(KEY_SELECTED_LINE, BuilderCodec.STRING), (o, i) -> o.selectedLine = i, o -> o.selectedLine)
                .addField(new KeyedCodec<>(KEY_CLEAR_SELECTION, BuilderCodec.STRING), (o, i) -> o.clearSelection = i, o -> o.clearSelection)
                .build();
        private String loggerFilter;
        private String minLevelFilter;
        private String textFilter;
        private String selectedLine;
        private String clearSelection;
        private LogUIEventData() {}
    }
}
