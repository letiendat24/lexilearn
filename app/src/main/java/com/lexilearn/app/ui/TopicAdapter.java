package com.lexilearn.app.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.lexilearn.app.R;
import com.lexilearn.app.model.Topic;
import java.util.List;

final class TopicAdapter extends RecyclerView.Adapter<TopicAdapter.Holder> {
    interface OnTopicClick { void onClick(Topic topic); }
    private final List<Topic> topics;
    private final OnTopicClick click;
    TopicAdapter(List<Topic> topics, OnTopicClick click) { this.topics = topics; this.click = click; }

    @NonNull @Override public Holder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
        return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_topic, parent, false));
    }

    @Override public void onBindViewHolder(@NonNull Holder holder, int position) {
        Topic topic = topics.get(position);
        holder.icon.setImageResource(TopicAppearance.iconRes(topic.icon));
        holder.icon.setBackground(TopicAppearance.background(topic.color));
        holder.name.setText(topic.name);
        if (topic.description == null || topic.description.trim().isEmpty()) {
            holder.description.setVisibility(View.GONE);
        } else {
            holder.description.setVisibility(View.VISIBLE);
            holder.description.setText(topic.description);
        }
        holder.count.setText(holder.itemView.getContext().getString(
                R.string.phase2_topic_progress, topic.memorizedCount, topic.wordCount));
        int pct = topic.wordCount == 0 ? 0 : (int) (100L * topic.memorizedCount / topic.wordCount);
        holder.percent.setText(holder.itemView.getContext().getString(R.string.home_goal_percent_format, pct));
        holder.progress.setIndicatorColor(TopicAppearance.colorInt(topic.color));
        holder.progress.setProgressCompat(pct, false);
        holder.itemView.setOnClickListener(v -> click.onClick(topic));
    }

    @Override public int getItemCount() { return topics.size(); }

    static final class Holder extends RecyclerView.ViewHolder {
        final ImageView icon;
        final TextView name, description, count, percent;
        final LinearProgressIndicator progress;

        Holder(View view) {
            super(view);
            icon = view.findViewById(R.id.topic_icon_img);
            name = view.findViewById(R.id.topic_name);
            description = view.findViewById(R.id.topic_description);
            count = view.findViewById(R.id.topic_count);
            percent = view.findViewById(R.id.topic_percent);
            progress = view.findViewById(R.id.topic_progress);
        }
    }
}
