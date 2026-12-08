package com.example.moneymanager;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.widget.ImageViewCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.moneymanager.databinding.ItemTransactionBinding;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class TransactionAdapter extends RecyclerView.Adapter<TransactionAdapter.VH> {

    public interface OnItemClick {
        void onClick(Transaction t);
    }

    private final List<Transaction> data = new ArrayList<>();
    private final Map<Long, String> walletNames = new HashMap<>();
    private final OnItemClick listener;

    public TransactionAdapter(OnItemClick listener) {
        this.listener = listener;
    }

    public void submit(List<Transaction> items, Map<Long, String> wallets) {
        data.clear();
        data.addAll(items);
        walletNames.clear();
        if (wallets != null) walletNames.putAll(wallets);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(ItemTransactionBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        bind(holder.binding, data.get(position), walletNames, listener);
    }

    static void bind(ItemTransactionBinding row, Transaction transaction,
                     Map<Long, String> walletNames, OnItemClick listener) {
        Context context = row.getRoot().getContext();
        String category = Transaction.displayCategory(transaction.category);
        String previousTitle = transaction.notes.isEmpty() ? category : transaction.notes;
        row.tvNotes.setText(transaction.title.isEmpty() ? previousTitle : transaction.title);

        String formattedAmount = Transaction.rupiah(transaction.amount);
        if (transaction.isTransfer) {
            row.tvAmount.setText(transaction.income
                    ? context.getString(R.string.cash_transaction_income, formattedAmount)
                    : context.getString(R.string.cash_transaction_expense, formattedAmount));
            row.tvAmount.setTextColor(context.getColor(R.color.cash_secondary));
        } else if (transaction.income) {
            row.tvAmount.setText(context.getString(R.string.cash_transaction_income, formattedAmount));
            row.tvAmount.setTextColor(context.getColor(R.color.cash_income_text));
        } else {
            row.tvAmount.setText(context.getString(R.string.cash_transaction_expense, formattedAmount));
            row.tvAmount.setTextColor(context.getColor(R.color.cash_text));
        }

        String walletLabel = walletNames != null ? walletNames.get(transaction.walletId) : null;
        if (walletLabel == null || walletLabel.isEmpty()) {
            int method = "Card".equals(transaction.method) ? R.string.cash_card : R.string.cash_cash;
            walletLabel = context.getString(method);
        }
        String primaryLabel = transaction.isTransfer
                ? context.getString(R.string.cash_transfer_label)
                : category;
        String details = context.getString(R.string.cash_transaction_detail, primaryLabel, walletLabel);
        if (transaction.photoPath != null) {
            details = context.getString(R.string.cash_transaction_detail, details,
                    context.getString(R.string.cash_receipt_detail));
        }
        row.tvDetails.setText(details);
        row.tvDate.setText(displayDate(transaction.date));

        row.categoryIcon.setImageResource(transaction.isTransfer ? R.drawable.ic_cash_transfer : iconFor(category));
        ImageViewCompat.setImageTintList(row.categoryIcon,
                ColorStateList.valueOf(context.getColor(R.color.cash_green)));
        row.getRoot().setOnClickListener(v -> listener.onClick(transaction));
    }

    private static String displayDate(String storedDate) {
        try {
            return new SimpleDateFormat("d MMM yyyy", MainActivity.INDONESIAN)
                    .format(new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(storedDate));
        } catch (ParseException e) {
            return storedDate;
        }
    }

    private static int iconFor(String category) {
        switch (category) {
            case "Makanan dan minuman":
                return R.drawable.ic_cash_food;
            case "Transportasi":
                return R.drawable.ic_cash_transport;
            case "Belanja":
                return R.drawable.ic_cash_shopping;
            default:
                return R.drawable.ic_cash_receipt;
        }
    }

    @Override
    public int getItemCount() {
        return data.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final ItemTransactionBinding binding;

        VH(ItemTransactionBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
