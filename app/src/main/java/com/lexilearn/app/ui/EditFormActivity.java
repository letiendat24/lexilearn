package com.lexilearn.app.ui;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.lexilearn.app.R;
import com.lexilearn.app.data.repository.TopicRepository;
import com.lexilearn.app.data.repository.VocabularyRepository;
import com.lexilearn.app.utils.DatabaseExecutor;
import com.lexilearn.app.utils.UserSession;

public final class EditFormActivity extends AppCompatActivity {
    private static final String EXTRA_KIND = "kind", EXTRA_ID = "entity_id", EXTRA_TOPIC = "topic_id";
    private static final String KIND_TOPIC = "topic", KIND_WORD = "word";
    private long id, topicId;
    private boolean isWord;
    private int selectedIconIndex = 0;
    private int selectedColorIndex = 0;
    private TextInputLayout primaryLayout, secondaryLayout, phoneticLayout, exampleLayout, translationLayout;
    private TextInputEditText primary, secondary, phonetic, example, translation;
    private TextView message, previewName, previewDesc, descCounter, selectedIconLabel, selectedColorLabel;
    private ImageView appearancePreview;
    private LinearLayout iconGrid, colorRow;
    private MaterialButton save;
    private ProgressBar loading;

    public static Intent topic(Context context, long id) {
        return new Intent(context, EditFormActivity.class).putExtra(EXTRA_KIND, KIND_TOPIC).putExtra(EXTRA_ID, id);
    }

    public static Intent word(Context context, long topicId, long id) {
        return new Intent(context, EditFormActivity.class).putExtra(EXTRA_KIND, KIND_WORD)
                .putExtra(EXTRA_TOPIC, topicId).putExtra(EXTRA_ID, id);
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_edit_form);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.form_root), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        isWord = KIND_WORD.equals(getIntent().getStringExtra(EXTRA_KIND));
        id = getIntent().getLongExtra(EXTRA_ID, 0);
        topicId = getIntent().getLongExtra(EXTRA_TOPIC, 0);
        if (isWord && topicId < 1) { finish(); return; }

        primaryLayout = findViewById(R.id.form_primary_layout);
        secondaryLayout = findViewById(R.id.form_secondary_layout);
        phoneticLayout = findViewById(R.id.form_phonetic_layout);
        exampleLayout = findViewById(R.id.form_example_layout);
        translationLayout = findViewById(R.id.form_translation_layout);
        primary = findViewById(R.id.form_primary);
        secondary = findViewById(R.id.form_secondary);
        phonetic = findViewById(R.id.form_phonetic);
        example = findViewById(R.id.form_example);
        translation = findViewById(R.id.form_translation);
        message = findViewById(R.id.form_message);
        loading = findViewById(R.id.form_loading);
        save = findViewById(R.id.form_save);
        TextView title = findViewById(R.id.form_title);
        appearancePreview = findViewById(R.id.form_appearance_preview);
        previewName = findViewById(R.id.form_preview_name);
        previewDesc = findViewById(R.id.form_preview_desc);
        descCounter = findViewById(R.id.form_desc_counter);
        selectedIconLabel = findViewById(R.id.form_selected_icon_label);
        selectedColorLabel = findViewById(R.id.form_selected_color_label);
        iconGrid = findViewById(R.id.form_icon_grid);
        colorRow = findViewById(R.id.form_color_row);

        if (isWord) {
            title.setText(id > 0 ? R.string.vocab_form_edit_title : R.string.vocab_form_create_title);
            primaryLayout.setHint(getString(R.string.vocab_form_english_label));
            secondaryLayout.setHint(getString(R.string.vocab_form_vietnamese_label));
            phoneticLayout.setHint(getString(R.string.vocab_form_phonetic_label));
            exampleLayout.setHint(getString(R.string.vocab_form_example_label));
            translationLayout.setHint(getString(R.string.vocab_form_translation_label));
            phoneticLayout.setVisibility(View.VISIBLE);
            exampleLayout.setVisibility(View.VISIBLE);
            translationLayout.setVisibility(View.VISIBLE);
            save.setText(R.string.vocab_form_btn_save);
        } else {
            title.setText(id > 0 ? R.string.topic_form_edit_title : R.string.topic_form_create_title);
            primaryLayout.setHint(getString(R.string.topic_form_name_label));
            secondaryLayout.setHint(getString(R.string.topic_form_desc_label));
            findViewById(R.id.form_preview_section).setVisibility(View.VISIBLE);
            findViewById(R.id.form_topic_appearance).setVisibility(View.VISIBLE);
            descCounter.setVisibility(View.VISIBLE);
            descCounter.setText(getString(R.string.topic_form_char_counter_format, 0));
            save.setText(id > 0 ? R.string.topic_form_btn_save : R.string.topic_form_btn_create);

            TextWatcher previewWatcher = new TextWatcher() {
                public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
                public void onTextChanged(CharSequence s, int start, int before, int count) { updatePreviewText(); }
                public void afterTextChanged(Editable e) { }
            };
            primary.addTextChangedListener(previewWatcher);
            secondary.addTextChangedListener(previewWatcher);

            buildIconPicker();
            buildColorPicker();
            updateAppearancePreview();
            updatePreviewText();
        }

        findViewById(R.id.form_back).setOnClickListener(v -> finish());
        findViewById(R.id.form_cancel).setOnClickListener(v -> finish());
        save.setOnClickListener(v -> save());
        if (id > 0) load();
    }

    private void buildIconPicker() {
        iconGrid.removeAllViews();
        float density = getResources().getDisplayMetrics().density;
        int tileSize = (int) (46 * density);
        int pad = (int) (11 * density);
        for (int i = 0; i < TopicAppearance.ICONS.length; i++) {
            final int index = i;
            FrameLayout wrapper = new FrameLayout(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, tileSize, 1f);
            lp.setMargins((int) (4 * density), 0, (int) (4 * density), 0);
            wrapper.setLayoutParams(lp);
            wrapper.setBackgroundResource(index == selectedIconIndex
                    ? R.drawable.bg_icon_tile_selected : R.drawable.bg_icon_tile_normal);

            ImageView iv = new ImageView(this);
            iv.setLayoutParams(new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            iv.setPadding(pad, pad, pad, pad);
            iv.setImageResource(TopicAppearance.iconRes(TopicAppearance.ICONS[index]));
            iv.setColorFilter(ContextCompat.getColor(this,
                    index == selectedIconIndex ? R.color.indigo_500 : R.color.text_secondary));
            wrapper.addView(iv);

            wrapper.setOnClickListener(v -> {
                selectedIconIndex = index;
                buildIconPicker();
                updateAppearancePreview();
            });
            iconGrid.addView(wrapper);
        }
    }

    private void buildColorPicker() {
        colorRow.removeAllViews();
        float density = getResources().getDisplayMetrics().density;
        int dotSize = (int) (40 * density);
        int checkPad = (int) (10 * density);
        for (int i = 0; i < TopicAppearance.COLORS.length; i++) {
            final int index = i;
            FrameLayout slot = new FrameLayout(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dotSize, 1f);
            slot.setLayoutParams(lp);

            FrameLayout dot = new FrameLayout(this);
            FrameLayout.LayoutParams dotLp = new FrameLayout.LayoutParams(dotSize, dotSize, Gravity.CENTER);
            dot.setLayoutParams(dotLp);
            dot.setBackground(TopicAppearance.circleBackground(TopicAppearance.COLORS[index]));

            if (index == selectedColorIndex) {
                ImageView check = new ImageView(this);
                check.setLayoutParams(new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                check.setPadding(checkPad, checkPad, checkPad, checkPad);
                check.setImageResource(R.drawable.ic_check);
                check.setColorFilter(ContextCompat.getColor(this, R.color.white));
                dot.addView(check);
            }

            dot.setOnClickListener(v -> {
                selectedColorIndex = index;
                buildColorPicker();
                updateAppearancePreview();
            });
            slot.addView(dot);
            colorRow.addView(slot);
        }
    }

    private void load() {
        setBusy(true);
        if (isWord) {
            VocabularyRepository repository = new VocabularyRepository(this);
            DatabaseExecutor.submit(() -> repository.get(id, UserSession.id(this)), (value, error) -> {
                if (isFinishing() || isDestroyed()) return;
                setBusy(false);
                if (error != null || value == null || value.topicId != topicId) {
                    showError(R.string.error_db);
                    save.setEnabled(false);
                    return;
                }
                primary.setText(value.english);
                secondary.setText(value.vietnamese);
                phonetic.setText(value.phonetic);
                example.setText(value.example);
                translation.setText(value.translation);
            });
        } else {
            TopicRepository repository = new TopicRepository(this);
            DatabaseExecutor.submit(() -> repository.get(id, UserSession.id(this)), (value, error) -> {
                if (isFinishing() || isDestroyed()) return;
                setBusy(false);
                if (error != null || value == null) {
                    showError(R.string.error_db);
                    save.setEnabled(false);
                    return;
                }
                primary.setText(value.name);
                secondary.setText(value.description);
                selectedIconIndex = TopicAppearance.index(TopicAppearance.ICONS, value.icon);
                selectedColorIndex = TopicAppearance.index(TopicAppearance.COLORS, value.color);
                buildIconPicker();
                buildColorPicker();
                updateAppearancePreview();
                updatePreviewText();
            });
        }
    }

    private void save() {
        String first = text(primary), second = text(secondary);
        primaryLayout.setError(null);
        secondaryLayout.setError(null);
        message.setVisibility(View.GONE);
        if (first.isEmpty()) {
            primaryLayout.setError(getString(isWord ? R.string.vocab_form_english_error : R.string.topic_form_name_error));
            return;
        }
        if (!isWord && first.length() > 100) {
            primaryLayout.setError(getString(R.string.topic_form_name_error_length));
            return;
        }
        if (isWord && second.isEmpty()) {
            secondaryLayout.setError(getString(R.string.vocab_form_vietnamese_error));
            return;
        }
        setBusy(true);
        if (isWord) {
            VocabularyRepository repository = new VocabularyRepository(this);
            String p = text(phonetic), e = text(example), t = text(translation);
            DatabaseExecutor.submit(() -> repository.save(id, topicId, first, second, p, e, t), (result, error) -> finishSave(error));
        } else {
            TopicRepository repository = new TopicRepository(this);
            String icon = TopicAppearance.ICONS[selectedIconIndex];
            String color = TopicAppearance.COLORS[selectedColorIndex];
            DatabaseExecutor.submit(() -> repository.save(id, first, second, icon, color), (result, error) -> finishSave(error));
        }
    }

    private void finishSave(Exception error) {
        if (isFinishing() || isDestroyed()) return;
        setBusy(false);
        if (error == null) { setResult(RESULT_OK); finish(); return; }
        String code = error.getMessage();
        if ("duplicate_word".equals(code)) primaryLayout.setError(getString(R.string.vocab_form_english_duplicate));
        else if ("duplicate_topic".equals(code)) primaryLayout.setError(getString(R.string.phase2_duplicate_topic));
        else if ("missing_topic".equals(code)) { showError(R.string.phase2_missing_topic); save.setEnabled(false); }
        else showError(R.string.error_db);
    }

    private void updateAppearancePreview() {
        if (isWord) return;
        appearancePreview.setImageResource(TopicAppearance.iconRes(TopicAppearance.ICONS[selectedIconIndex]));
        appearancePreview.setBackground(TopicAppearance.background(TopicAppearance.COLORS[selectedColorIndex]));
        selectedIconLabel.setText(TopicAppearance.iconLabels(this)[selectedIconIndex]);
        selectedColorLabel.setText(TopicAppearance.colorLabels(this)[selectedColorIndex]);
    }

    private void updatePreviewText() {
        if (isWord) return;
        String nameText = text(primary);
        String descText = text(secondary);
        previewName.setText(nameText.isEmpty() ? getString(R.string.topic_form_preview_default_name) : nameText);
        previewDesc.setText(descText.isEmpty() ? getString(R.string.topic_form_preview_default_desc) : descText);
        int len = secondary.getText() == null ? 0 : secondary.getText().length();
        descCounter.setText(getString(R.string.topic_form_char_counter_format, Math.min(len, 160)));
    }

    private void setBusy(boolean busy) {
        loading.setVisibility(busy ? View.VISIBLE : View.GONE);
        save.setEnabled(!busy);
    }

    private void showError(int id) {
        message.setText(id);
        message.setVisibility(View.VISIBLE);
    }

    private static String text(TextInputEditText input) {
        return input.getText() == null ? "" : input.getText().toString().trim();
    }
}
