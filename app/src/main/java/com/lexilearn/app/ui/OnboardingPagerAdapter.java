package com.lexilearn.app.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.lexilearn.app.R;

final class OnboardingPagerAdapter extends RecyclerView.Adapter<OnboardingPagerAdapter.Holder> {
    static final class Page {
        final int iconRes;
        final int badgeRes;
        final int titleRes;
        final int descRes;

        Page(int iconRes, int badgeRes, int titleRes, int descRes) {
            this.iconRes = iconRes;
            this.badgeRes = badgeRes;
            this.titleRes = titleRes;
            this.descRes = descRes;
        }
    }

    private final Page[] pages = {
        new Page(R.drawable.ic_topic_book, R.string.onboarding_feature_topics,
                R.string.onboarding_page1_title, R.string.onboarding_page1_desc),
        new Page(R.drawable.ic_bolt, R.string.onboarding_feature_flashcard,
                R.string.onboarding_page2_title, R.string.onboarding_page2_desc),
        new Page(R.drawable.ic_quiz, R.string.onboarding_feature_quiz,
                R.string.onboarding_page3_title, R.string.onboarding_page3_desc)
    };

    @NonNull @Override public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_onboarding_page, parent, false));
    }

    @Override public void onBindViewHolder(@NonNull Holder holder, int position) {
        Page p = pages[position];
        holder.icon.setImageResource(p.iconRes);
        holder.badge.setText(p.badgeRes);
        holder.title.setText(p.titleRes);
        holder.desc.setText(p.descRes);
    }

    @Override public int getItemCount() { return pages.length; }

    static final class Holder extends RecyclerView.ViewHolder {
        final ImageView icon;
        final TextView badge, title, desc;

        Holder(View v) {
            super(v);
            icon = v.findViewById(R.id.onboarding_slide_icon);
            badge = v.findViewById(R.id.onboarding_slide_badge);
            title = v.findViewById(R.id.onboarding_slide_title);
            desc = v.findViewById(R.id.onboarding_slide_desc);
        }
    }
}
