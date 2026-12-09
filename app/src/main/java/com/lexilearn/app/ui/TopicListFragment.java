package com.lexilearn.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.chip.ChipGroup;
import com.lexilearn.app.R;
import com.lexilearn.app.data.repository.TopicRepository;
import com.lexilearn.app.utils.DatabaseExecutor;
import com.lexilearn.app.utils.UserSession;

public final class TopicListFragment extends Fragment {
    private int requestVersion;
    private final Handler searchHandler = new Handler(Looper.getMainLooper());
    private final Runnable searchTask = this::load;
    private TopicRepository repository;
    private EditText search;
    private ChipGroup filterChips;
    private ProgressBar loading;
    private TextView message;
    private RecyclerView list;
    private String selectedStatus = "all";

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup parent, @Nullable Bundle state) {
        return inflater.inflate(R.layout.fragment_topics, parent, false);
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        repository = new TopicRepository(requireContext());
        search = view.findViewById(R.id.topic_search);
        loading = view.findViewById(R.id.topic_loading);
        message = view.findViewById(R.id.topic_message);
        list = view.findViewById(R.id.topic_list);
        filterChips = view.findViewById(R.id.topic_filter_chips);
        list.setLayoutManager(new LinearLayoutManager(requireContext()));

        filterChips.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            int id = checkedIds.get(0);
            if (id == R.id.topic_chip_new) selectedStatus = "new";
            else if (id == R.id.topic_chip_learning) selectedStatus = "learning";
            else if (id == R.id.topic_chip_memorized) selectedStatus = "memorized";
            else selectedStatus = "all";
            load();
        });

        view.findViewById(R.id.topic_add).setOnClickListener(v ->
                startActivity(EditFormActivity.topic(requireContext(), 0)));
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchHandler.removeCallbacks(searchTask);
                searchHandler.postDelayed(searchTask, 250);
            }
            public void afterTextChanged(Editable e) { }
        });
    }

    @Override public void onResume() {
        super.onResume();
        if (search != null) load();
    }

    @Override public void onDestroyView() {
        searchHandler.removeCallbacks(searchTask);
        requestVersion++;
        search = null;
        filterChips = null;
        loading = null;
        message = null;
        list = null;
        super.onDestroyView();
    }

    private void load() {
        if (search == null) return;
        final int version = ++requestVersion;
        String query = search.getText().toString();
        String status = selectedStatus;
        loading.setVisibility(View.VISIBLE);
        message.setVisibility(View.GONE);
        DatabaseExecutor.submit(() -> repository.list(query, UserSession.id(requireContext()), status), (topics, error) -> {
            if (version != requestVersion || getView() == null) return;
            loading.setVisibility(View.GONE);
            if (error != null) {
                list.setAdapter(null);
                message.setText(R.string.error_db);
                message.setVisibility(View.VISIBLE);
                return;
            }
            list.setAdapter(new TopicAdapter(topics, topic -> {
                Intent intent = new Intent(requireContext(), TopicDetailActivity.class);
                intent.putExtra(TopicDetailActivity.EXTRA_TOPIC_ID, topic.id);
                startActivity(intent);
            }));
            if (topics.isEmpty()) {
                message.setText(query.trim().isEmpty() ? R.string.topics_empty_title : R.string.phase2_no_search_results);
                message.setVisibility(View.VISIBLE);
            }
        });
    }
}
