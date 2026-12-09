package com.lexilearn.app.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import com.lexilearn.app.R;

public final class TopicAppearance {
    public static final String[] ICONS={"book","chat","travel","computer","food","star"};
    public static final String[] COLORS={"#3F51B5","#00BCD4","#009688","#795548","#F44336","#9C27B0"};
    private static final String[] SYMBOLS={"📚","💬","✈️","💻","🍽️","⭐"};
    private static final int[] DRAWABLES={
        R.drawable.ic_topic_book, R.drawable.ic_topic_chat, R.drawable.ic_topic_travel,
        R.drawable.ic_topic_computer, R.drawable.ic_topic_food, R.drawable.ic_topic_star
    };
    private static final int[] ICON_LABELS={R.string.phase2_icon_book,R.string.phase2_icon_chat,
        R.string.phase2_icon_travel,R.string.phase2_icon_computer,R.string.phase2_icon_food,R.string.phase2_icon_star};
    private static final int[] COLOR_LABELS={R.string.phase2_color_indigo,R.string.phase2_color_cyan,
        R.string.phase2_color_teal,R.string.phase2_color_brown,R.string.phase2_color_red,R.string.phase2_color_purple};
    private TopicAppearance() { }
    public static int index(String[] choices,String value) {
        for (int i=0;i<choices.length;i++) if (choices[i].equals(value)) return i;
        return 0;
    }
    public static String symbol(String icon) { return SYMBOLS[index(ICONS,icon)]; }
    public static int iconRes(String icon) { return DRAWABLES[index(ICONS, icon)]; }
    public static int colorInt(String color) { return Color.parseColor(COLORS[index(COLORS, color)]); }
    public static String[] iconLabels(Context context) {
        String[] labels=new String[ICON_LABELS.length];
        for (int i=0;i<labels.length;i++) labels[i]=context.getString(ICON_LABELS[i]);
        return labels;
    }
    public static String[] colorLabels(Context context) {
        String[] labels=new String[COLOR_LABELS.length];
        for (int i=0;i<labels.length;i++) labels[i]=context.getString(COLOR_LABELS[i]);
        return labels;
    }
    public static GradientDrawable background(String color) {
        GradientDrawable drawable=new GradientDrawable();
        drawable.setColor(Color.parseColor(COLORS[index(COLORS,color)]));
        drawable.setCornerRadius(28f);
        return drawable;
    }
    public static GradientDrawable circleBackground(String color) {
        GradientDrawable drawable=new GradientDrawable();
        drawable.setShape(GradientDrawable.OVAL);
        drawable.setColor(Color.parseColor(COLORS[index(COLORS,color)]));
        return drawable;
    }
}
