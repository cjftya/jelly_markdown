package com.core.jellymarkdown.ui;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.core.jellymarkdown.R;
import com.core.jellymarkdown.model.TocItem;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.color.MaterialColors;

import java.util.Collections;
import java.util.List;

public class TocBottomSheet extends BottomSheetDialogFragment {

    public interface TocSelectionListener {
        void onTocItemSelected(String anchorId);
    }

    private final List<TocItem> tocItems;
    private final TocSelectionListener listener;

    public TocBottomSheet() {
        this.tocItems = Collections.emptyList();
        this.listener = null;
    }

    public TocBottomSheet(List<TocItem> tocItems, TocSelectionListener listener) {
        this.tocItems = tocItems != null ? tocItems : Collections.emptyList();
        this.listener = listener;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.layout_toc_bottom_sheet, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        if (listener == null && savedInstanceState != null) {
            dismissAllowingStateLoss();
            return;
        }

        RecyclerView rvToc = view.findViewById(R.id.rv_toc);
        TextView tvTocEmpty = view.findViewById(R.id.tv_toc_empty);
        TextView tvTocCount = view.findViewById(R.id.tv_toc_count);

        if (tocItems.isEmpty()) {
            rvToc.setVisibility(View.GONE);
            tvTocEmpty.setVisibility(View.VISIBLE);
            tvTocCount.setVisibility(View.GONE);
        } else {
            rvToc.setVisibility(View.VISIBLE);
            tvTocEmpty.setVisibility(View.GONE);
            tvTocCount.setVisibility(View.VISIBLE);
            tvTocCount.setText(getString(R.string.toc_heading_count, tocItems.size()));
            rvToc.setLayoutManager(new LinearLayoutManager(getContext()));
            rvToc.setAdapter(new TocAdapter());
        }
    }

    private class TocAdapter extends RecyclerView.Adapter<TocViewHolder> {

        @NonNull
        @Override
        public TocViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_toc, parent, false);
            return new TocViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull TocViewHolder holder, int position) {
            TocItem item = tocItems.get(position);
            int level = Math.max(1, Math.min(6, item.getLevel()));
            holder.tvTitle.setText(item.getTitle());
            holder.tvLevel.setText(getString(R.string.toc_level_label, level));

            float density = getResources().getDisplayMetrics().density;
            int indentLeft = (int) ((level - 1) * 16 * density) + (int) (20 * density);
            holder.itemView.setPadding(
                    indentLeft,
                    holder.itemView.getPaddingTop(),
                    holder.itemView.getPaddingRight(),
                    holder.itemView.getPaddingBottom()
            );

            GradientDrawable pillBg = new GradientDrawable();
            pillBg.setCornerRadius(6f * density);
            if (level <= 2) {
                pillBg.setColor(MaterialColors.getColor(
                        holder.tvLevel, com.google.android.material.R.attr.colorSecondaryContainer, Color.LTGRAY));
                holder.tvLevel.setTextColor(MaterialColors.getColor(
                        holder.tvLevel, com.google.android.material.R.attr.colorOnSecondaryContainer, Color.DKGRAY));
            } else {
                pillBg.setColor(MaterialColors.getColor(
                        holder.tvLevel, com.google.android.material.R.attr.colorSurfaceContainerHigh, Color.LTGRAY));
                holder.tvLevel.setTextColor(MaterialColors.getColor(
                        holder.tvLevel, com.google.android.material.R.attr.colorOnSurfaceVariant, Color.DKGRAY));
            }
            holder.tvLevel.setBackground(pillBg);

            if (level == 1) {
                holder.tvTitle.setTextSize(16);
                holder.tvTitle.setTypeface(null, android.graphics.Typeface.BOLD);
            } else if (level == 2) {
                holder.tvTitle.setTextSize(15);
                holder.tvTitle.setTypeface(null, android.graphics.Typeface.BOLD);
            } else {
                holder.tvTitle.setTextSize(14);
                holder.tvTitle.setTypeface(null, android.graphics.Typeface.NORMAL);
            }

            holder.itemView.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onTocItemSelected(item.getAnchorId());
                }
                dismiss();
            });
        }

        @Override
        public int getItemCount() {
            return tocItems.size();
        }
    }

    private static class TocViewHolder extends RecyclerView.ViewHolder {
        final TextView tvLevel;
        final TextView tvTitle;

        TocViewHolder(View view) {
            super(view);
            this.tvLevel = view.findViewById(R.id.tv_item_level);
            this.tvTitle = view.findViewById(R.id.tv_item_title);
        }
    }
}
