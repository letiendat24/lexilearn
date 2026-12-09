package com.lexilearn.app.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import com.lexilearn.app.R;
import com.lexilearn.app.model.Vocabulary;
import java.util.List;

final class VocabularyAdapter extends RecyclerView.Adapter<VocabularyAdapter.Holder> {
    interface OnWordClick { void onClick(Vocabulary word); }
    interface OnSpeakClick { void onSpeak(Vocabulary word); }

    private final List<Vocabulary> words;
    private final OnWordClick click;
    private final OnSpeakClick speak;

    VocabularyAdapter(List<Vocabulary> words, OnWordClick click) {
        this(words, click, null);
    }

    VocabularyAdapter(List<Vocabulary> words, OnWordClick click, OnSpeakClick speak) {
        this.words = words;
        this.click = click;
        this.speak = speak;
    }

    @NonNull @Override public Holder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
        return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_vocabulary, parent, false));
    }

    @Override public void onBindViewHolder(@NonNull Holder h, int position) {
        Vocabulary word = words.get(position);
        h.english.setText(word.english);
        h.meaning.setText(word.vietnamese);

        if (word.phonetic == null || word.phonetic.trim().isEmpty()) {
            h.phonetic.setVisibility(View.GONE);
        } else {
            h.phonetic.setVisibility(View.VISIBLE);
            h.phonetic.setText(word.phonetic);
        }

        if (word.example == null || word.example.trim().isEmpty()) {
            h.example.setVisibility(View.GONE);
        } else {
            h.example.setVisibility(View.VISIBLE);
            h.example.setText("\"" + word.example + "\"");
        }

        if ("memorized".equals(word.status)) {
            h.status.setText(R.string.status_memorized);
            h.status.setBackgroundResource(R.drawable.bg_pill_green);
            h.status.setTextColor(ContextCompat.getColor(h.itemView.getContext(), R.color.color_green_text));
        } else if ("learning".equals(word.status)) {
            h.status.setText(R.string.status_learning);
            h.status.setBackgroundResource(R.drawable.bg_pill_orange);
            h.status.setTextColor(ContextCompat.getColor(h.itemView.getContext(), R.color.color_amber_accent));
        } else {
            h.status.setText(R.string.status_new);
            h.status.setBackgroundResource(R.drawable.bg_pill_gray);
            h.status.setTextColor(ContextCompat.getColor(h.itemView.getContext(), R.color.text_secondary));
        }

        if (speak != null) {
            h.speak.setVisibility(View.VISIBLE);
            h.speak.setOnClickListener(v -> speak.onSpeak(word));
        } else {
            h.speak.setVisibility(View.GONE);
        }

        h.itemView.setOnClickListener(v -> click.onClick(word));
    }

    @Override public int getItemCount() { return words.size(); }

    static final class Holder extends RecyclerView.ViewHolder {
        final TextView english, phonetic, meaning, status, example;
        final ImageButton speak;

        Holder(View v) {
            super(v);
            english = v.findViewById(R.id.word_english);
            phonetic = v.findViewById(R.id.word_phonetic);
            meaning = v.findViewById(R.id.word_meaning);
            status = v.findViewById(R.id.word_status);
            example = v.findViewById(R.id.word_example);
            speak = v.findViewById(R.id.word_speak);
        }
    }
}
