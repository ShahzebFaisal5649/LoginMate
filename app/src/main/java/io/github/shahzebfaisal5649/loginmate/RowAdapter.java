package io.github.shahzebfaisal5649.loginmate;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

/** Two-line rows, used for notes and for the activity log. */
final class RowAdapter extends RecyclerView.Adapter<RowAdapter.Holder> {

    static final class Row {
        final String title;
        final String detail;
        final Runnable onClick;

        Row(String title, String detail, Runnable onClick) {
            this.title = title;
            this.detail = detail;
            this.onClick = onClick;
        }
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final TextView title;
        final TextView detail;

        Holder(View view) {
            super(view);
            title = view.findViewById(R.id.row_title);
            detail = view.findViewById(R.id.row_detail);
        }
    }

    private final List<Row> rows = new ArrayList<>();

    void submit(List<Row> next) {
        rows.clear();
        rows.addAll(next);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_row, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        Row row = rows.get(position);
        holder.title.setText(row.title);
        holder.detail.setText(row.detail);
        holder.itemView.setClickable(row.onClick != null);
        holder.itemView.setFocusable(row.onClick != null);
        holder.itemView.setOnClickListener(row.onClick == null ? null : v -> row.onClick.run());
    }

    @Override
    public int getItemCount() {
        return rows.size();
    }
}
