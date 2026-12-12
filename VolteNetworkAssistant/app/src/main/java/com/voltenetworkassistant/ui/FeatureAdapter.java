package com.voltenetworkassistant.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.voltenetworkassistant.R;

import java.util.List;

/** Home screen list. One row = one {@link Feature}, layout: view_home_feature.xml. */
public class FeatureAdapter extends RecyclerView.Adapter<FeatureAdapter.ViewHolder> {

    public interface OnFeatureClickListener {
        void onFeatureClick(Feature feature);
    }

    public static final class Feature {
        public final int titleRes;
        public final int subtitleRes;
        public final int iconRes;
        public final boolean highlighted;
        public final Class<?> destination;

        public Feature(@StringRes int titleRes, @StringRes int subtitleRes, @DrawableRes int iconRes,
                       boolean highlighted, Class<?> destination) {
            this.titleRes = titleRes;
            this.subtitleRes = subtitleRes;
            this.iconRes = iconRes;
            this.highlighted = highlighted;
            this.destination = destination;
        }
    }

    private final List<Feature> items;
    private final OnFeatureClickListener listener;

    public FeatureAdapter(List<Feature> items, OnFeatureClickListener listener) {
        this.items = items;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.view_home_feature, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Feature feature = items.get(position);
        holder.title.setText(feature.titleRes);
        holder.subtitle.setText(feature.subtitleRes);
        holder.icon.setImageResource(feature.iconRes);
        if (feature.highlighted) {
            holder.iconWell.setBackgroundResource(R.drawable.bg_icon_tile);
            holder.iconWell.setBackgroundTintList(
                    android.content.res.ColorStateList.valueOf(
                            ContextCompat.getColor(holder.itemView.getContext(), R.color.volte_step_blue_bg)));
        } else {
            holder.iconWell.setBackgroundResource(R.drawable.bg_icon_tile);
            holder.iconWell.setBackgroundTintList(null);
        }
        holder.itemView.setOnClickListener(v -> listener.onFeatureClick(feature));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static final class ViewHolder extends RecyclerView.ViewHolder {
        final TextView title;
        final TextView subtitle;
        final ImageView icon;
        final View iconWell;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            title = itemView.findViewById(R.id.featureTitle);
            subtitle = itemView.findViewById(R.id.featureSubtitle);
            icon = itemView.findViewById(R.id.featureIcon);
            iconWell = itemView.findViewById(R.id.featureIconWell);
        }
    }
}
