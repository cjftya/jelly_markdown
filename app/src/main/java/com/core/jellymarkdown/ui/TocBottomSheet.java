package com.core.jellymarkdown.ui;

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
import java.util.List;

public class TocBottomSheet extends BottomSheetDialogFragment {

    public interface TocSelectionListener {
        void onTocItemSelected(String anchorId);
    }

    private final List<TocItem> tocItems;
    private final TocSelectionListener listener;

    public TocBottomSheet(List<TocItem> tocItems, TocSelectionListener listener) {
        this.tocItems = tocItems;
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

        RecyclerView rvToc = view.findViewById(R.id.rv_toc);
        TextView tvTocEmpty = view.findViewById(R.id.tv_toc_empty);

        if (tocItems == null || tocItems.isEmpty()) {
            rvToc.setVisibility(View.GONE);
            tvTocEmpty.setVisibility(View.VISIBLE);
        } else {
            rvToc.setVisibility(View.VISIBLE);
            tvTocEmpty.setVisibility(View.GONE);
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
            holder.tvTitle.setText(item.getTitle());

            // Calculate indentation based on level (h1 = level 1, h2 = level 2, etc.)
            float density = getResources().getDisplayMetrics().density;
            int indentLeft = (int) ((item.getLevel() - 1) * 20 * density) + (int) (16 * density);
            holder.tvTitle.setPadding(indentLeft, holder.tvTitle.getPaddingTop(), holder.tvTitle.getPaddingRight(), holder.tvTitle.getPaddingBottom());

            // Text formatting based on level
            if (item.getLevel() == 1) {
                holder.tvTitle.setTextSize(17);
                holder.tvTitle.setTypeface(null, android.graphics.Typeface.BOLD);
            } else if (item.getLevel() == 2) {
                holder.tvTitle.setTextSize(16);
                holder.tvTitle.setTypeface(null, android.graphics.Typeface.BOLD);
            } else if (item.getLevel() == 3) {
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
        final TextView tvTitle;

        TocViewHolder(View view) {
            super(view);
            this.tvTitle = view.findViewById(R.id.tv_item_title);
        }
    }
}
