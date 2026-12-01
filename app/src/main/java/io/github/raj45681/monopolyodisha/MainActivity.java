package io.github.raj45681.monopolyodisha;

import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.webkit.WebView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.ComponentActivity;
import androidx.activity.OnBackPressedCallback;
import androidx.core.view.ViewCompat;

import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends ComponentActivity implements TableView.Listener {
    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;
    private static final Typeface DISPLAY = Typeface.create("serif", Typeface.NORMAL);
    private static final Typeface MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    private static final int[] PORTRAITS = {
            R.drawable.avatar_0, R.drawable.avatar_1, R.drawable.avatar_2, R.drawable.avatar_3,
            R.drawable.avatar_4, R.drawable.avatar_5, R.drawable.avatar_6, R.drawable.avatar_7,
            R.drawable.avatar_8, R.drawable.avatar_9
    };
    private static final String[] AVATAR_NAMES = {
            "Chicken", "Fox", "Frog", "Pigeon", "Cat", "Bear", "Rabbit", "Red panda", "Raccoon", "Duck"
    };

    private enum Screen { TITLE, PLAY, SETTINGS, CREATE, JOIN, TABLE }

    private final ExecutorService network = Executors.newSingleThreadExecutor();
    private RoomClient rooms;
    private SharedPreferences preferences;
    private GameMusic music;
    private Palette palette;
    private Screen screen = Screen.TITLE;
    private Screen settingsFrom = Screen.TITLE;
    private RoomClient.Seat activeSeat;
    private TableView table;
    private Dialog tableOptions;
    private boolean dark;
    private boolean musicOn;
    private boolean foreground;
    private boolean entering;
    private int capacity = RoomClient.DEFAULT_CAPACITY;
    private int avatar;
    private String nameDraft;
    private String inviteDraft = "";
    private EditText nameInput;
    private EditText codeInput;

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        rooms = new RoomClient(this);
        preferences = rooms.preferences();
        music = new GameMusic(this);
        dark = preferences.getBoolean("dark", true);
        musicOn = preferences.getBoolean("music", false);
        palette = new Palette(dark);
        RoomClient.Profile profile = rooms.profile();
        nameDraft = profile.name;
        avatar = profile.avatar;

        configureWindow();
        if ((getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            WebView.setWebContentsDebuggingEnabled(true);
        }
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                back();
            }
        });
        if (state == null) {
            showTitle(true);
        } else {
            restoreScreen(state);
        }
    }

    private void configureWindow() {
        Window window = getWindow();
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false);
        }
        if (Build.VERSION.SDK_INT >= 29) {
            window.setNavigationBarContrastEnforced(false);
            window.setStatusBarContrastEnforced(false);
        }
    }

    private void restoreScreen(Bundle state) {
        screen = Screen.valueOf(state.getString("screen", Screen.TITLE.name()));
        settingsFrom = Screen.valueOf(state.getString("settingsFrom", Screen.TITLE.name()));
        capacity = state.getInt("capacity", RoomClient.DEFAULT_CAPACITY);
        avatar = state.getInt("avatar", avatar);
        nameDraft = state.getString("name", nameDraft);
        inviteDraft = state.getString("invite", "");
        activeSeat = rooms.seat(state.getString("room", ""));
        switch (screen) {
            case TABLE -> {
                if (activeSeat == null) showTitle(false);
                else showTable();
            }
            case SETTINGS -> showSettings(settingsFrom);
            case CREATE -> showRoomForm(false);
            case JOIN -> showRoomForm(true);
            case PLAY -> showPlay();
            case TITLE -> showTitle(false);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        captureForm();
        state.putString("screen", screen.name());
        state.putString("settingsFrom", settingsFrom.name());
        state.putInt("capacity", capacity);
        state.putInt("avatar", avatar);
        state.putString("name", nameDraft);
        state.putString("invite", inviteDraft);
        if (activeSeat != null) {
            state.putString("room", activeSeat.code);
        }
        super.onSaveInstanceState(state);
    }

    @Override
    protected void onResume() {
        super.onResume();
        foreground = true;
        music.setPlaying(musicOn);
        if (table != null) {
            table.onForeground(true);
        }
    }

    @Override
    protected void onPause() {
        foreground = false;
        music.setPlaying(false);
        if (table != null) {
            table.onForeground(false);
        }
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (tableOptions != null) {
            tableOptions.dismiss();
        }
        destroyTable();
        music.release();
        network.shutdown();
        super.onDestroy();
    }

    private void back() {
        if (entering) {
            return;
        }
        switch (screen) {
            case TITLE -> finish();
            case PLAY -> showTitle(false);
            case CREATE, JOIN -> {
                captureForm();
                showPlay();
            }
            case SETTINGS -> {
                if (settingsFrom == Screen.TABLE && activeSeat != null) showTable();
                else showTitle(false);
            }
            case TABLE -> table.handleBack();
        }
    }

    private void showTitle(boolean animate) {
        screen = Screen.TITLE;
        clearForm();
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(palette.background);
        addArtwork(root, MATCH, false);

        FrameLayout shade = new FrameLayout(this);
        shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                dark ? new int[]{0x1d121a26, 0x00121a26, 0x22121a26, 0xd9121a26, Palette.NIGHT}
                        : new int[]{0x23121a26, 0x00121a26, 0x05f5efe3, 0xdef5efe3, 0xfff5efe3}));
        root.addView(shade, new FrameLayout.LayoutParams(MATCH, MATCH));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        CenteredColumn content = new CenteredColumn(432);
        content.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        content.setPadding(dp(34), dp(220), dp(34), dp(27));
        scroll.addView(content, new FrameLayout.LayoutParams(MATCH, WRAP, Gravity.CENTER_HORIZONTAL));
        root.addView(scroll, new FrameLayout.LayoutParams(MATCH, MATCH));

        TextView monopoly = text("MONOPOLY", 15, dark ? Palette.GOLD : palette.accent, MEDIUM);
        monopoly.setLetterSpacing(.27f);
        monopoly.setGravity(Gravity.CENTER);
        monopoly.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        content.addView(monopoly);

        TextView odisha = text("Odisha", 68, palette.text, DISPLAY);
        odisha.setGravity(Gravity.CENTER);
        odisha.setContentDescription(getString(R.string.app_name));
        ViewCompat.setAccessibilityHeading(odisha, true);
        odisha.setLetterSpacing(-.045f);
        content.addView(odisha);

        LinearLayout rule = new LinearLayout(this);
        rule.setGravity(Gravity.CENTER);
        rule.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        View line = new View(this);
        line.setBackgroundColor(dark ? 0xff836f57 : 0xffaf8860);
        rule.addView(line, new LinearLayout.LayoutParams(dp(28), dp(1)));
        View diamond = new View(this);
        diamond.setRotation(45);
        diamond.setBackgroundColor(dark ? Palette.GOLD : palette.accent);
        LinearLayout.LayoutParams center = new LinearLayout.LayoutParams(dp(5), dp(5));
        center.leftMargin = dp(9);
        center.rightMargin = dp(9);
        rule.addView(diamond, center);
        View secondLine = new View(this);
        secondLine.setBackgroundColor(dark ? 0xff836f57 : 0xffaf8860);
        rule.addView(secondLine, new LinearLayout.LayoutParams(dp(28), dp(1)));
        add(content, rule, 12);
        gap(content, 23);

        Button play = button("Start game", true);
        play.setOnClickListener(view -> showPlay());
        add(content, play, 0);
        Button settings = button("Settings", false);
        settings.setOnClickListener(view -> showSettings(Screen.TITLE));
        add(content, settings, 10);

        RoomClient.Seat last = rooms.lastSeat();
        if (last != null) {
            Button resume = textButton("Resume last room");
            resume.setOnClickListener(view -> enterTable(last));
            add(content, resume, 3);
        }

        showRoot(root, scroll, false, !dark);
        if (animate && Settings.Global.getFloat(getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f) {
            content.setAlpha(0f);
            content.setTranslationY(dp(9));
            content.animate().alpha(1f).translationY(0f).setDuration(330).start();
        }
    }

    private void showPlay() {
        screen = Screen.PLAY;
        clearForm();
        ScreenLayout layout = new ScreenLayout("Start game", true);
        actionCard(layout.content, "Join room", "Enter an invitation code", false, () -> showRoomForm(true));
        actionCard(layout.content, "Create room", "Host a table for 2–8 players", true, () -> {
            capacity = RoomClient.DEFAULT_CAPACITY;
            showRoomForm(false);
        });
        layout.show();
    }

    private void actionCard(LinearLayout parent, String title, String description, boolean create, Runnable action) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(16), dp(16), dp(16));
        row.setMinimumHeight(dp(92));
        row.setFocusable(true);
        row.setBackground(touch(palette.surface, palette.border, 21));
        row.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override
            public void onInitializeAccessibilityNodeInfo(View host, android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(Button.class.getName());
            }
        });
        row.setContentDescription(title + ", " + description);
        row.setOnClickListener(view -> action.run());

        GameGlyph glyph = new GameGlyph(this, create ? GameGlyph.DICE : GameGlyph.INVITE, palette.accent);
        glyph.setBackground(shape(palette.selected, Color.TRANSPARENT, 14));
        row.addView(glyph, new LinearLayout.LayoutParams(dp(48), dp(48)));
        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        words.addView(text(title, 23, palette.text, DISPLAY));
        TextView detail = text(description, 14, palette.muted, Typeface.DEFAULT);
        add(words, detail, 5);
        LinearLayout.LayoutParams wordsParams = new LinearLayout.LayoutParams(0, WRAP, 1);
        wordsParams.leftMargin = dp(15);
        wordsParams.rightMargin = dp(8);
        row.addView(words, wordsParams);
        row.addView(new GameGlyph(this, GameGlyph.NEXT, palette.accent), new LinearLayout.LayoutParams(dp(21), dp(24)));
        add(parent, row, 13);
    }

    private void showSettings(Screen from) {
        clearForm();
        screen = Screen.SETTINGS;
        settingsFrom = from;
        ScreenLayout layout = new ScreenLayout("Settings", false);
        TextView appearance = heading("Appearance");
        add(layout.content, appearance, 8);

        LinearLayout choices = new LinearLayout(this);
        Button light = themeButton("Light", !dark, false);
        Button night = themeButton("Dark", dark, true);
        LinearLayout.LayoutParams lightLayout = new LinearLayout.LayoutParams(0, WRAP, 1);
        lightLayout.rightMargin = dp(10);
        choices.addView(light, lightLayout);
        choices.addView(night, new LinearLayout.LayoutParams(0, WRAP, 1));
        add(layout.content, choices, 11);

        add(layout.content, heading("Audio"), 31);
        LinearLayout audio = new LinearLayout(this);
        audio.setGravity(Gravity.CENTER_VERTICAL);
        audio.setPadding(dp(15), dp(12), dp(15), dp(12));
        audio.setBackground(shape(palette.surface, palette.border, 19));
        Switch musicSwitch = new Switch(this);
        musicSwitch.setText(R.string.music);
        musicSwitch.setTextSize(17);
        musicSwitch.setTextColor(palette.text);
        musicSwitch.setTypeface(MEDIUM);
        musicSwitch.setMinimumHeight(dp(44));
        musicSwitch.setSwitchPadding(dp(22));
        musicSwitch.setChecked(musicOn);
        musicSwitch.setThumbTintList(new ColorStateList(
                new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
                new int[]{palette.accent, palette.muted}));
        musicSwitch.setTrackTintList(new ColorStateList(
                new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
                new int[]{palette.selected, palette.border}));
        musicSwitch.setOnCheckedChangeListener((button, selected) -> {
            musicOn = selected;
            preferences.edit().putBoolean("music", musicOn).apply();
            music.setPlaying(foreground && musicOn);
        });
        audio.addView(musicSwitch, new LinearLayout.LayoutParams(MATCH, WRAP));
        add(layout.content, audio, 11);
        add(layout.content, text("Plays while the game is open.", 14, palette.muted, Typeface.DEFAULT), 8);

        Button done = button(from == Screen.TABLE ? "Back to table" : "Done", true);
        done.setOnClickListener(view -> back());
        add(layout.content, done, 32);
        layout.show();
    }

    private Button themeButton(String title, boolean selected, boolean useDark) {
        Button choice = button(title, false);
        choice.setSelected(selected);
        choice.setTextColor(selected ? palette.accent : palette.text);
        choice.setBackground(touch(selected ? palette.selected : palette.surface,
                selected ? palette.accent : palette.border, 15));
        choice.setOnClickListener(view -> {
            if (dark == useDark) {
                return;
            }
            dark = useDark;
            preferences.edit().putBoolean("dark", dark).apply();
            palette = new Palette(dark);
            if (table != null) {
                table.setDark(dark);
            }
            showSettings(settingsFrom);
        });
        return choice;
    }

    private void showRoomForm(boolean joining) {
        screen = joining ? Screen.JOIN : Screen.CREATE;
        ScreenLayout layout = new ScreenLayout(joining ? "Join room" : "Create room", false);
        LinearLayout form = layout.content;
        if (joining) {
            codeInput = field("Room code or invite link",
                    InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS, 300);
            codeInput.setText(inviteDraft);
            codeInput.setImeOptions(EditorInfo.IME_ACTION_NEXT);
            TextView label = heading("Room invitation");
            label.setLabelFor(codeInput.getId());
            add(form, label, 6);
            LinearLayout inviteRow = new LinearLayout(this);
            inviteRow.setGravity(Gravity.CENTER_VERTICAL);
            inviteRow.addView(codeInput, new LinearLayout.LayoutParams(0, WRAP, 1));
            Button paste = button("Paste", false);
            LinearLayout.LayoutParams pasteParams = new LinearLayout.LayoutParams(WRAP, WRAP);
            pasteParams.leftMargin = dp(8);
            inviteRow.addView(paste, pasteParams);
            paste.setOnClickListener(view -> pasteInvite());
            add(form, inviteRow, 8);
        } else {
            codeInput = null;
        }

        nameInput = field("Your name", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS, 40);
        nameInput.setText(nameDraft);
        nameInput.setImeOptions(EditorInfo.IME_ACTION_DONE);
        if (codeInput != null) {
            codeInput.setNextFocusForwardId(nameInput.getId());
        }
        TextView nameLabel = heading("Display name");
        nameLabel.setLabelFor(nameInput.getId());
        add(form, nameLabel, joining ? 18 : 6);
        add(form, nameInput, 8);

        LinearLayout portraitHeading = new LinearLayout(this);
        portraitHeading.setGravity(Gravity.CENTER_VERTICAL);
        portraitHeading.addView(heading("Choose your avatar"), new LinearLayout.LayoutParams(0, WRAP, 1));
        TextView selectedName = text(AVATAR_NAMES[avatar], 14, palette.accent, MEDIUM);
        selectedName.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        portraitHeading.addView(selectedName);
        add(form, portraitHeading, 22);
        add(form, avatarPicker(selectedName), 9);

        if (!joining) {
            add(form, heading("Table size"), 21);
            add(form, capacityPicker(), 8);
        }

        TextView error = text("", 14, palette.error, MEDIUM);
        error.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        error.setVisibility(View.GONE);
        add(form, error, 11);

        Button submit = button(joining ? "Join table" : "Open table", true);
        add(form, submit, 19);
        Runnable submitRoom = () -> submitRoom(joining, form, submit, error);
        submit.setOnClickListener(view -> submitRoom.run());
        nameInput.setOnEditorActionListener((view, action, event) -> {
            if (action != EditorInfo.IME_ACTION_DONE) return false;
            submitRoom.run();
            return true;
        });
        layout.show();
    }

    private void pasteInvite() {
        ClipboardManager clipboard = getSystemService(ClipboardManager.class);
        ClipData clip = clipboard.getPrimaryClip();
        if (clip != null && clip.getItemCount() > 0 && clip.getItemAt(0).getText() != null) {
            codeInput.setText(clip.getItemAt(0).getText().toString().trim());
            codeInput.setSelection(codeInput.length());
        } else {
            Toast.makeText(this, "Copy a room invite first.", Toast.LENGTH_SHORT).show();
        }
    }

    private LinearLayout avatarPicker(TextView selectedName) {
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        FrameLayout[] holders = new FrameLayout[PORTRAITS.length];
        for (int row = 0; row < 2; row++) {
            LinearLayout line = new LinearLayout(this);
            for (int column = 0; column < 5; column++) {
                int index = row * 5 + column;
                FrameLayout slot = new FrameLayout(this);
                slot.setClipToOutline(true);
                slot.setMinimumHeight(dp(52));
                slot.setFocusable(true);
                slot.setContentDescription(AVATAR_NAMES[index]);
                slot.setPadding(dp(4), dp(4), dp(4), dp(4));
                slot.setForeground(new RippleDrawable(ColorStateList.valueOf(0x227b5a34), null, null));
                ImageView portrait = new ImageView(this);
                portrait.setImageResource(PORTRAITS[index]);
                portrait.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                portrait.setScaleType(ImageView.ScaleType.CENTER_CROP);
                portrait.setBackground(shape(palette.raised, Color.TRANSPARENT, 8));
                portrait.setClipToOutline(true);
                slot.addView(portrait, new FrameLayout.LayoutParams(MATCH, MATCH));
                LinearLayout.LayoutParams position = new LinearLayout.LayoutParams(0, dp(54), 1);
                if (column > 0) position.leftMargin = dp(6);
                line.addView(slot, position);
                holders[index] = slot;
                slot.setOnClickListener(view -> {
                    for (int i = 0; i < holders.length; i++) {
                        updateAvatar(holders[i], i == index);
                    }
                    avatar = index;
                    selectedName.setText(AVATAR_NAMES[index]);
                });
                updateAvatar(slot, index == avatar);
            }
            add(grid, line, row == 0 ? 0 : 6);
        }
        return grid;
    }

    private void updateAvatar(FrameLayout slot, boolean selected) {
        slot.setSelected(selected);
        slot.setBackground(shape(selected ? palette.selected : palette.surface,
                selected ? palette.accent : palette.border, 13));
    }

    private LinearLayout capacityPicker() {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(4), dp(2), dp(4), dp(2));
        row.setBackground(shape(palette.surface, palette.border, 16));
        Button minus = textButton("−");
        minus.setContentDescription("Fewer seats");
        minus.setTextSize(23);
        row.addView(minus, new LinearLayout.LayoutParams(dp(51), dp(49)));
        TextView size = text("", 16, palette.text, MEDIUM);
        size.setGravity(Gravity.CENTER);
        size.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        row.addView(size, new LinearLayout.LayoutParams(0, WRAP, 1));
        Button plus = textButton("+");
        plus.setContentDescription("More seats");
        plus.setTextSize(23);
        row.addView(plus, new LinearLayout.LayoutParams(dp(51), dp(49)));

        Runnable indicate = () -> {
            size.setText(getResources().getQuantityString(R.plurals.player_count, capacity, capacity));
            minus.setEnabled(capacity > 2);
            plus.setEnabled(capacity < 8);
            minus.setAlpha(capacity > 2 ? 1f : .4f);
            plus.setAlpha(capacity < 8 ? 1f : .4f);
        };
        minus.setOnClickListener(view -> {
            capacity--;
            indicate.run();
        });
        plus.setOnClickListener(view -> {
            capacity++;
            indicate.run();
        });
        indicate.run();
        return row;
    }

    private void submitRoom(boolean joining, LinearLayout form, Button submit, TextView error) {
        if (entering) return;
        captureForm();
        String name = RoomClient.cleanName(nameDraft);
        if (!RoomClient.validName(name)) {
            inputError(error, "Choose a display name with 1–20 characters.", nameInput);
            return;
        }
        String code = joining ? RoomClient.inviteCode(inviteDraft) : "";
        if (joining && code.isEmpty()) {
            inputError(error, "Enter the 10-character code or paste a Monopoly Odisha invite.", codeInput);
            return;
        }

        RoomClient.Profile profile = new RoomClient.Profile(name, avatar);
        rooms.saveProfile(profile);
        error.setVisibility(View.GONE);
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(form.getWindowToken(), 0);
        entering = true;
        int partySize = capacity;
        setControlsEnabled(form, false);
        submit.setText(joining ? "Joining…" : "Opening table…");
        network.execute(() -> {
            try {
                RoomClient.Seat seat = rooms.enter(profile, code, partySize);
                runOnUiThread(() -> {
                    if (isDestroyed() || isFinishing()) return;
                    entering = false;
                    enterTable(seat);
                });
            } catch (RoomClient.RoomError exception) {
                runOnUiThread(() -> submissionFailed(joining, form, submit, error, exception.getMessage()));
            } catch (IOException exception) {
                runOnUiThread(() -> submissionFailed(joining, form, submit, error,
                        "Couldn’t reach the table service. Check your connection and try again."));
            }
        });
    }

    private void submissionFailed(boolean joining, LinearLayout form, Button submit, TextView error, String message) {
        if (isDestroyed() || isFinishing()) return;
        entering = false;
        setControlsEnabled(form, true);
        submit.setText(joining ? "Join table" : "Open table");
        inputError(error, message, null);
    }

    private void setControlsEnabled(View view, boolean enabled) {
        if (view instanceof ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) {
                setControlsEnabled(group.getChildAt(i), enabled);
            }
        }
        if (view.isClickable() || view instanceof EditText) {
            // Keep intrinsic restrictions such as the 2–8 seat range when the request finishes.
            if (enabled && Boolean.TRUE.equals(view.getTag(R.id.restore_enabled))) view.setEnabled(true);
            if (!enabled) {
                view.setTag(R.id.restore_enabled, view.isEnabled());
                view.setEnabled(false);
            }
        }
    }

    private void inputError(TextView error, String message, EditText field) {
        error.setText(message);
        error.setVisibility(View.VISIBLE);
        if (field != null) field.requestFocus();
        error.post(() -> error.requestRectangleOnScreen(new android.graphics.Rect(0, 0, error.getWidth(), error.getHeight())));
    }

    private void captureForm() {
        if (nameInput != null) nameDraft = nameInput.getText().toString();
        if (codeInput != null) inviteDraft = codeInput.getText().toString();
    }

    private void clearForm() {
        nameInput = null;
        codeInput = null;
    }

    private void enterTable(RoomClient.Seat seat) {
        destroyTable();
        activeSeat = seat;
        showTable();
    }

    private void showTable() {
        screen = Screen.TABLE;
        clearForm();
        if (table == null) {
            table = new TableView(this, activeSeat, rooms.profile(), dark, this);
        }
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(palette.background);
        if (table.getParent() instanceof ViewGroup parent) {
            parent.removeView(table);
        }
        root.addView(table, new FrameLayout.LayoutParams(MATCH, MATCH));
        showRoot(root, table, !dark, !dark);
    }

    @Override
    public void showOptions() {
        if (screen != Screen.TABLE || (tableOptions != null && tableOptions.isShowing())) {
            return;
        }
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout menu = new LinearLayout(this);
        menu.setOrientation(LinearLayout.VERTICAL);
        menu.setPadding(dp(22), dp(24), dp(22), dp(14));
        menu.setBackground(shape(palette.surface, palette.border, 24));
        TextView title = text("Table options", 29, palette.text, DISPLAY);
        ViewCompat.setAccessibilityHeading(title, true);
        add(menu, title, 0);
        add(menu, text(RoomClient.displayCode(activeSeat.code), 14, palette.accent, MEDIUM), 5);
        Button keep = button("Keep playing", true);
        keep.setOnClickListener(view -> dialog.dismiss());
        add(menu, keep, 21);
        Button share = button("Share invite", false);
        share.setOnClickListener(view -> {
            String invite = RoomClient.invite(activeSeat.code);
            dialog.dismiss();
            Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, invite);
            startActivity(Intent.createChooser(send, "Share table invite"));
        });
        add(menu, share, 8);
        Button settings = button("Settings", false);
        settings.setOnClickListener(view -> {
            dialog.dismiss();
            showSettings(Screen.TABLE);
        });
        add(menu, settings, 8);
        Button home = textButton(getString(R.string.return_to_title));
        home.setOnClickListener(view -> {
            dialog.dismiss();
            backToTitle();
        });
        add(menu, home, 3);

        FrameLayout wrapper = new FrameLayout(this);
        wrapper.setPadding(dp(12), 0, dp(12), dp(8));
        FrameLayout.LayoutParams position = new FrameLayout.LayoutParams(
                Math.min(getResources().getDisplayMetrics().widthPixels - dp(24), dp(490)), WRAP, Gravity.CENTER_HORIZONTAL);
        wrapper.addView(menu, position);
        dialog.setContentView(wrapper);
        dialog.setOnDismissListener(closed -> tableOptions = null);
        tableOptions = dialog;
        dialog.show();
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setGravity(Gravity.BOTTOM);
            window.setDimAmount(.52f);
            window.setLayout(MATCH, WRAP);
        }
    }

    @Override
    public void copyInvite() {
        if (activeSeat == null) return;
        ClipboardManager clipboard = getSystemService(ClipboardManager.class);
        clipboard.setPrimaryClip(ClipData.newPlainText("Monopoly Odisha invitation", RoomClient.invite(activeSeat.code)));
        if (Build.VERSION.SDK_INT < 33) {
            Toast.makeText(this, "Table invite copied.", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void backToTitle() {
        destroyTable();
        activeSeat = null;
        showTitle(false);
    }

    @Override
    public void seatClosed() {
        if (activeSeat == null) return;
        rooms.forget(activeSeat);
        if (tableOptions != null) tableOptions.dismiss();
        backToTitle();
    }

    private void destroyTable() {
        if (table != null) {
            table.release();
            table = null;
        }
    }

    private void showRoot(FrameLayout root, View safe, boolean darkStatusIcons, boolean darkNavigationIcons) {
        if (Build.VERSION.SDK_INT >= 30) {
            root.setOnApplyWindowInsetsListener((view, insets) -> {
                android.graphics.Insets edges = insets.getInsets(
                        WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                int keyboard = insets.getInsets(WindowInsets.Type.ime()).bottom;
                safe.setPadding(edges.left, edges.top, edges.right, Math.max(edges.bottom, keyboard));
                return insets;
            });
        } else {
            applyLegacyInsets(root, safe, darkStatusIcons, darkNavigationIcons);
        }
        setContentView(root);
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController controller = getWindow().getInsetsController();
            if (controller != null) {
                int bars = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                int appearance = (darkStatusIcons ? WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS : 0)
                        | (darkNavigationIcons ? WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS : 0);
                controller.setSystemBarsAppearance(appearance, bars);
            }
        }
        root.requestApplyInsets();
    }

    @SuppressWarnings("deprecation")
    private void applyLegacyInsets(View root, View safe, boolean darkStatusIcons, boolean darkNavigationIcons) {
        int visibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
        if (darkStatusIcons) visibility |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        if (darkNavigationIcons) visibility |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        getWindow().getDecorView().setSystemUiVisibility(visibility);
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            safe.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets;
        });
    }

    private void addArtwork(FrameLayout root, int height, boolean banner) {
        ImageView image = new ImageView(this);
        image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        image.setImageResource(R.drawable.intro_scene);
        root.addView(image, new FrameLayout.LayoutParams(MATCH, height));
        if (banner) {
            View overlay = new View(this);
            overlay.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{0x66121a26, 0x41121a26, palette.background}));
            root.addView(overlay, new FrameLayout.LayoutParams(MATCH, height));
        }
    }

    private TextView text(String title, int size, int color, Typeface typeface) {
        TextView text = new TextView(this);
        text.setText(title);
        text.setTextSize(size);
        text.setTextColor(color);
        text.setTypeface(typeface);
        text.setIncludeFontPadding(false);
        return text;
    }

    private TextView heading(String title) {
        TextView heading = text(title, 15, palette.text, MEDIUM);
        ViewCompat.setAccessibilityHeading(heading, true);
        return heading;
    }

    private Button button(String title, boolean prominent) {
        Button button = new Button(this);
        button.setAllCaps(false);
        button.setText(title);
        button.setTextSize(16);
        button.setTypeface(MEDIUM);
        button.setTextColor(prominent ? Palette.INK : palette.text);
        button.setMinHeight(dp(54));
        button.setMinimumHeight(dp(54));
        button.setStateListAnimator(null);
        button.setPadding(dp(15), dp(9), dp(15), dp(9));
        button.setBackground(touch(prominent ? Palette.GOLD : palette.surface,
                prominent ? 0xffd6a365 : palette.border, 16));
        return button;
    }

    private Button textButton(String title) {
        Button button = button(title, false);
        button.setMinHeight(dp(46));
        button.setMinimumHeight(dp(46));
        button.setTextColor(palette.accent);
        button.setBackground(touch(Color.TRANSPARENT, Color.TRANSPARENT, 12));
        return button;
    }

    private EditText field(String hint, int inputType, int limit) {
        EditText edit = new EditText(this);
        edit.setId(View.generateViewId());
        edit.setSingleLine(true);
        edit.setInputType(inputType);
        edit.setFilters(new InputFilter[]{new InputFilter.LengthFilter(limit)});
        edit.setTextColor(palette.text);
        edit.setHintTextColor(palette.muted);
        edit.setTextSize(16);
        edit.setHint(hint);
        edit.setMinimumHeight(dp(54));
        edit.setPadding(dp(14), dp(9), dp(14), dp(9));
        edit.setBackground(shape(palette.surface, palette.border, 14));
        edit.setOnFocusChangeListener((view, focused) -> view.setBackground(
                shape(palette.surface, focused ? palette.accent : palette.border, 14)));
        return edit;
    }

    private GradientDrawable shape(int fill, int outline, int radius) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(fill);
        background.setCornerRadius(dp(radius));
        if (outline != Color.TRANSPARENT) background.setStroke(dp(1), outline);
        return background;
    }

    private RippleDrawable touch(int fill, int outline, int radius) {
        return new RippleDrawable(ColorStateList.valueOf(dark ? 0x35ebbd78 : 0x3179511a),
                shape(fill, outline, radius), shape(Color.WHITE, Color.TRANSPARENT, radius));
    }

    private void add(LinearLayout parent, View child, int topMargin) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(MATCH, WRAP);
        params.topMargin = dp(topMargin);
        parent.addView(child, params);
    }

    private void gap(LinearLayout parent, int height) {
        parent.addView(new View(this), new LinearLayout.LayoutParams(MATCH, dp(height)));
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private final class CenteredColumn extends LinearLayout {
        private final int maxWidth;

        CenteredColumn(int width) {
            super(MainActivity.this);
            maxWidth = dp(width);
            setOrientation(VERTICAL);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int width = Math.min(MeasureSpec.getSize(widthMeasureSpec), maxWidth);
            super.onMeasure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), heightMeasureSpec);
        }
    }

    private final class ScreenLayout {
        final FrameLayout root = new FrameLayout(MainActivity.this);
        final ScrollView scroll = new ScrollView(MainActivity.this);
        final CenteredColumn content = new CenteredColumn(540);
        final boolean illustrated;

        ScreenLayout(String title, boolean illustrated) {
            this.illustrated = illustrated;
            root.setBackgroundColor(palette.background);
            if (illustrated) addArtwork(root, dp(285), true);
            root.addView(scroll, new FrameLayout.LayoutParams(MATCH, MATCH));
            scroll.setFillViewport(true);
            scroll.setVerticalScrollBarEnabled(false);
            content.setFocusableInTouchMode(true);
            content.setPadding(dp(21), dp(11), dp(21), dp(26));
            scroll.addView(content, new FrameLayout.LayoutParams(MATCH, WRAP, Gravity.CENTER_HORIZONTAL));

            GameGlyph previous = new GameGlyph(MainActivity.this, GameGlyph.BACK,
                    illustrated ? Palette.GOLD : palette.accent);
            previous.setFocusable(true);
            previous.setContentDescription("Back");
            previous.setBackground(touch(illustrated ? 0xe8121a26 : palette.surface,
                    illustrated ? 0xff927957 : palette.border, 16));
            previous.setOnClickListener(view -> back());
            content.addView(previous, new LinearLayout.LayoutParams(dp(48), dp(48)));
            if (illustrated) gap(content, 174);
            else gap(content, 20);
            TextView caption = text(title, 36, palette.text, DISPLAY);
            caption.setLetterSpacing(-.035f);
            ViewCompat.setAccessibilityHeading(caption, true);
            add(content, caption, 0);
            gap(content, 14);
        }

        void show() {
            showRoot(root, scroll, !dark && !illustrated, !dark);
            content.requestFocus();
        }
    }
}
