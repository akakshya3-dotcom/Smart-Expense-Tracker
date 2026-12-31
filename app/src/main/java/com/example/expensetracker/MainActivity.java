
package com.example.expensetracker;

import android.os.Bundle;
import android.app.AlertDialog;
import android.view.View;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.widget.*;
import android.graphics.pdf.PdfDocument;
import android.os.Environment;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import android.content.Intent;
import androidx.core.content.FileProvider;
import android.net.Uri;

import androidx.appcompat.app.AppCompatActivity;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import com.google.mlkit.vision.text.Text;
import android.content.Intent;
import android.net.Uri;
import androidx.core.content.FileProvider;

import com.example.expensetracker.database.AppDatabase;
import com.example.expensetracker.dao.TransactionDao;
import com.example.expensetracker.model.Transaction;
// Google ML Kit OCR
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {
    private ActivityResultLauncher<String[]> receiptPickerLauncher;

    TextView txtBalance, txtIncome, txtExpense;
    Button btnAddTransaction;
    TextView txtBudget, txtSpent, txtRemainingBudget;
    Button btnSetBudget;
    Button btnExportPdf;
    Button btnSharePdf;
    Button btnScanReceipt;
    LinearLayout transactionContainer;
    LinearLayout categoryContainer;
    FrameLayout pieChartContainer;
    LinearLayout monthlyReportContainer;
    FrameLayout monthlyComparisonContainer;

    double totalIncome = 30000;
    double totalExpense = 5000;
    double monthlyBudget = 0;

    private TransactionDao transactionDao;

    private ExecutorService databaseExecutor =
            Executors.newSingleThreadExecutor();

    private List<Transaction> currentTransactions =
            new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        receiptPickerLauncher = registerForActivityResult(
                new ActivityResultContracts.OpenDocument(),
                uri -> {
                    if (uri != null) {
                        processReceiptImage(uri);
                    }
                }
        );
        setContentView(R.layout.activity_main);

        txtBalance = findViewById(R.id.txtBalance);
        txtIncome = findViewById(R.id.txtIncome);
        txtExpense = findViewById(R.id.txtExpense);
        txtBudget = findViewById(R.id.txtBudget);
        txtSpent = findViewById(R.id.txtSpent);
        txtRemainingBudget = findViewById(R.id.txtRemainingBudget);

        btnSetBudget = findViewById(R.id.btnSetBudget);
        btnExportPdf = findViewById(R.id.btnExportPdf);
        btnSharePdf = findViewById(R.id.btnSharePdf);
        btnScanReceipt = findViewById(R.id.btnScanReceipt);
        android.content.SharedPreferences preferences =
                getSharedPreferences("BudgetPrefs", MODE_PRIVATE);

        monthlyBudget = preferences.getFloat("monthlyBudget", 0);
        btnSetBudget.setOnClickListener(v -> showBudgetDialog());
        btnExportPdf.setOnClickListener(v -> generatePdfReport());
        btnSharePdf.setOnClickListener(v -> sharePdfReport());
        btnScanReceipt.setOnClickListener(v ->
                receiptPickerLauncher.launch(new String[]{"image/*"}));

        updateBudgetDisplay();

        transactionContainer =
                findViewById(R.id.transactionContainer);
        categoryContainer =
                findViewById(R.id.categoryContainer);
        monthlyReportContainer =
                findViewById(R.id.monthlyReportContainer);
        pieChartContainer =
                findViewById(R.id.pieChartContainer);
        monthlyComparisonContainer =
                findViewById(R.id.monthlyComparisonContainer);

        btnAddTransaction =
                findViewById(R.id.btnAddTransaction);

        transactionDao = AppDatabase
                .getDatabase(getApplicationContext())
                .transactionDao();

        loadTransactions();

        btnAddTransaction.setOnClickListener(
                v -> showTransactionDialog()
        );
    }
    private void showBudgetDialog() {

        EditText input = new EditText(this);
        input.setInputType(
                android.text.InputType.TYPE_CLASS_NUMBER |
                        android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
        );

        input.setHint("Enter monthly budget");

        new AlertDialog.Builder(this)
                .setTitle("Set Monthly Budget")
                .setView(input)
                .setPositiveButton("Save", (dialog, which) -> {

                    String value = input.getText().toString();

                    if (!value.isEmpty()) {

                        monthlyBudget = Float.parseFloat(value);

                        getSharedPreferences(
                                "BudgetPrefs", MODE_PRIVATE
                        ).edit()
                                .putFloat("monthlyBudget", (float) monthlyBudget)
                                .apply();

                        updateBudgetDisplay();

                        Toast.makeText(this,
                                "Budget saved successfully!",
                                Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
    // Load transactions from Room Database
    private void loadTransactions() {

        databaseExecutor.execute(() -> {

            List<Transaction> transactions =
                    transactionDao.getAllTransactions();

            double incomeTotal = 30000;
            double expenseTotal = 5000;

            for (Transaction t : transactions) {

                if (t.type.equals("Income")) {
                    incomeTotal += t.amount;
                } else {
                    expenseTotal += t.amount;
                }
            }

            final double finalIncome = incomeTotal;
            final double finalExpense = expenseTotal;

            runOnUiThread(() -> {

                totalIncome = finalIncome;
                totalExpense = finalExpense;

                currentTransactions =
                        new ArrayList<>(transactions);

                updateDashboard();
                updateMonthlyReport();
                updateMonthlyComparison();
                updateBudgetDisplay();
            });
        });
    }

    // Add transaction dialog
    private void showTransactionDialog() {

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(40, 20, 40, 10);

        RadioGroup typeGroup = new RadioGroup(this);
        typeGroup.setOrientation(RadioGroup.HORIZONTAL);

        RadioButton income = new RadioButton(this);
        income.setText("Income");
        income.setId(View.generateViewId());

        RadioButton expense = new RadioButton(this);
        expense.setText("Expense");
        expense.setId(View.generateViewId());
        expense.setChecked(true);

        typeGroup.addView(income);
        typeGroup.addView(expense);

        EditText amount = new EditText(this);
        amount.setHint("Enter amount");
        amount.setInputType(8194);

        EditText category = new EditText(this);
        category.setHint("Enter category");

        layout.addView(typeGroup);
        layout.addView(amount);
        layout.addView(category);

        new AlertDialog.Builder(this)
                .setTitle("Add Transaction")
                .setView(layout)

                .setPositiveButton("Save", (dialog, which) -> {

                    String value = amount.getText().toString().trim();
                    String cat = category.getText().toString().trim();

                    if (value.isEmpty() || cat.isEmpty()) {
                        Toast.makeText(this,
                                "Enter amount and category",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }

                    double money;

                    try {
                        money = Double.parseDouble(value);
                    } catch (NumberFormatException e) {
                        Toast.makeText(this,
                                "Enter a valid amount",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }

                    if (money <= 0) {
                        Toast.makeText(this,
                                "Amount must be greater than zero",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }

                    Transaction transaction = new Transaction();

                    transaction.type = income.isChecked()
                            ? "Income" : "Expense";

                    transaction.amount = money;
                    transaction.category = cat;
                    transaction.date = System.currentTimeMillis();

                    databaseExecutor.execute(() -> {

                        transactionDao.insert(transaction);

                        runOnUiThread(() -> {

                            loadTransactions();

                            Toast.makeText(this,
                                    "Transaction saved successfully!",
                                    Toast.LENGTH_SHORT).show();
                        });
                    });
                })

                .setNegativeButton("Cancel", null)
                .show();
    }

    // Update dashboard and transaction list
    private void updateDashboard() {

        double balance = totalIncome - totalExpense;

        txtBalance.setText(String.format(Locale.getDefault(),
                "₹ %.2f", balance));

        txtIncome.setText(String.format(Locale.getDefault(),
                "₹ %.2f", totalIncome));

        txtExpense.setText(String.format(Locale.getDefault(),
                "₹ %.2f", totalExpense));

        transactionContainer.removeAllViews();

        if (currentTransactions.isEmpty()) {

            TextView emptyText = new TextView(this);
            emptyText.setText(
                    "No transactions yet. Add your first transaction!"
            );
            emptyText.setTextColor(0xFF64748B);
            emptyText.setTextSize(14);
            emptyText.setPadding(12, 18, 12, 18);

            transactionContainer.addView(emptyText);
        }

        for (Transaction t : currentTransactions) {

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.setPadding(8, 8, 8, 8);

            TextView details = new TextView(this);
            String transactionDate =
                    new java.text.SimpleDateFormat(
                            "dd MMM yyyy",
                            Locale.getDefault()
                    ).format(new java.util.Date(t.date));

            details.setText(String.format(Locale.getDefault(),
                    "%s - %s\n₹ %.2f\nDate: %s",
                    t.type, t.category, t.amount, transactionDate));

            details.setTextSize(14);
            details.setTextColor(0xFF172554);

            LinearLayout.LayoutParams textParams =
                    new LinearLayout.LayoutParams(
                            0,
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            1
                    );

            details.setLayoutParams(textParams);

            Button deleteButton = new Button(this);
            deleteButton.setText("Delete");
            deleteButton.setTextSize(12);
            deleteButton.setTextColor(0xFFFFFFFF);
            deleteButton.setBackgroundTintList(
                    android.content.res.ColorStateList.valueOf(
                            0xFFDC2626
                    )
            );

            deleteButton.setOnClickListener(v -> {

                new AlertDialog.Builder(this)
                        .setTitle("Confirm Delete")
                        .setMessage(
                                "Are you sure you want to delete this transaction?"
                        )
                        .setPositiveButton("Delete", (d, w) -> {

                            databaseExecutor.execute(() -> {

                                transactionDao.delete(t);

                                runOnUiThread(() -> {

                                    loadTransactions();

                                    Toast.makeText(this,
                                            "Transaction deleted!",
                                            Toast.LENGTH_SHORT).show();
                                });
                            });
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
            });

            row.addView(details);
            row.addView(deleteButton);

            transactionContainer.addView(row);

            View divider = new View(this);
            divider.setBackgroundColor(0xFFE2E8F0);

            LinearLayout.LayoutParams dividerParams =
                    new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            1
                    );

            transactionContainer.addView(divider, dividerParams);
        }
        // Category-wise expense summary
        categoryContainer.removeAllViews();

        Map<String, Double> expenseByCategory =
                new LinkedHashMap<>();

        for (Transaction t : currentTransactions) {

            if (t.type.equals("Expense")) {

                String category = t.category;

                double oldAmount =
                        expenseByCategory.containsKey(category)
                                ? expenseByCategory.get(category)
                                : 0.0;

                expenseByCategory.put(
                        category, oldAmount + t.amount
                );
            }
        }

        if (expenseByCategory.isEmpty()) {

            TextView empty = new TextView(this);
            empty.setText("No expenses recorded yet");
            empty.setTextColor(0xFF64748B);
            empty.setTextSize(14);

            categoryContainer.addView(empty);

        } else {

            for (Map.Entry<String, Double> entry :
                    expenseByCategory.entrySet()) {

                TextView item = new TextView(this);

                item.setText(String.format(
                        Locale.getDefault(),
                        "%s : ₹ %.2f",
                        entry.getKey(),
                        entry.getValue()
                ));

                item.setTextSize(16);
                item.setTextColor(0xFF172554);
                item.setPadding(8, 12, 8, 12);

                categoryContainer.addView(item);
            }
        }
        // Update Expense Pie Chart
        pieChartContainer.removeAllViews();

        if (!expenseByCategory.isEmpty()) {

            PieChartView pieChart =
                    new PieChartView(this, expenseByCategory);

            pieChartContainer.addView(
                    pieChart,
                    new FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.MATCH_PARENT,
                            FrameLayout.LayoutParams.MATCH_PARENT
                    )
            );
        }
    }

    private void updateMonthlyReport() {

        monthlyReportContainer.removeAllViews();

        Map<String, Double> monthlyExpenses =
                new LinkedHashMap<>();

        java.text.SimpleDateFormat monthFormat =
                new java.text.SimpleDateFormat(
                        "MMMM yyyy",
                        Locale.getDefault()
                );

        for (Transaction t : currentTransactions) {

            if (t.type.equals("Expense")) {

                String month = monthFormat.format(
                        new java.util.Date(t.date)
                );

                double oldAmount =
                        monthlyExpenses.containsKey(month)
                                ? monthlyExpenses.get(month)
                                : 0.0;

                monthlyExpenses.put(
                        month,
                        oldAmount + t.amount
                );
            }
        }

        if (monthlyExpenses.isEmpty()) {

            TextView empty = new TextView(this);
            empty.setText("No monthly expenses available");
            empty.setTextSize(14);

            monthlyReportContainer.addView(empty);

        } else {

            for (Map.Entry<String, Double> entry :
                    monthlyExpenses.entrySet()) {

                TextView item = new TextView(this);

                item.setText(String.format(
                        Locale.getDefault(),
                        "%s : ₹ %.2f",
                        entry.getKey(),
                        entry.getValue()
                ));

                item.setTextSize(16);
                item.setPadding(8, 12, 8, 12);
                item.setTextColor(0xFF172554);

                monthlyReportContainer.addView(item);
            }
        }
    }

    private void updateMonthlyComparison() {

        monthlyComparisonContainer.removeAllViews();

        Map<String, Double> monthlyExpenses = new LinkedHashMap<>();

        java.text.SimpleDateFormat monthFormat =
                new java.text.SimpleDateFormat(
                        "MMMM yyyy",
                        Locale.getDefault()
                );

        for (Transaction t : currentTransactions) {

            if (t.type.equals("Expense")) {

                String month = monthFormat.format(
                        new java.util.Date(t.date)
                );

                double oldAmount =
                        monthlyExpenses.containsKey(month)
                                ? monthlyExpenses.get(month)
                                : 0.0;

                monthlyExpenses.put(month, oldAmount + t.amount);
            }
        }

        if (monthlyExpenses.isEmpty()) {

            TextView empty = new TextView(this);
            empty.setText("No monthly expenses available");
            monthlyComparisonContainer.addView(empty);
            return;
        }

        double maxAmount = 0;

        for (double amount : monthlyExpenses.values()) {
            if (amount > maxAmount) {
                maxAmount = amount;
            }
        }


        int index = 0;

        for (Map.Entry<String, Double> entry :
                monthlyExpenses.entrySet()) {

            int percentage = (int)
                    ((entry.getValue() / maxAmount) * 100);

            TextView label = new TextView(this);

            label.setText(String.format(
                    Locale.getDefault(),
                    "%s : ₹ %.2f  (%d%%)",
                    entry.getKey(),
                    entry.getValue(),
                    percentage
            ));

            label.setTextSize(14);
            label.setTextColor(0xFF172554);
            label.setPadding(4, 8, 4, 4);

            monthlyComparisonContainer.addView(label);

            android.widget.ProgressBar bar =
                    new android.widget.ProgressBar(
                            this,
                            null,
                            android.R.attr.progressBarStyleHorizontal
                    );

            bar.setMax(100);
            bar.setProgress(percentage);

            int color = index % 2 == 0
                    ? 0xFF2563EB
                    : 0xFF16A34A;

            bar.setProgressTintList(
                    android.content.res.ColorStateList.valueOf(color)
            );

            LinearLayout.LayoutParams params =
                    new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            30
                    );

            monthlyComparisonContainer.addView(bar, params);

            index++;
        }


    }

    private void updateBudgetDisplay() {

        txtBudget.setText(
                String.format(Locale.getDefault(),
                        "Monthly Budget: ₹ %.2f", monthlyBudget)
        );

        txtSpent.setText(
                String.format(Locale.getDefault(),
                        "Amount Spent: ₹ %.2f", totalExpense)
        );

        double remaining = monthlyBudget - totalExpense;

        txtRemainingBudget.setText(
                String.format(Locale.getDefault(),
                        "Remaining Budget: ₹ %.2f", remaining)
        );
    }


    private void generatePdfReport() {

        PdfDocument pdfDocument = new PdfDocument();

        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        int pageWidth = 595;
        int pageHeight = 842;
        int pageNumber = 1;
        int y;

        PdfDocument.PageInfo pageInfo =
                new PdfDocument.PageInfo.Builder(
                        pageWidth, pageHeight, pageNumber
                ).create();

        PdfDocument.Page page = pdfDocument.startPage(pageInfo);
        Canvas canvas = page.getCanvas();

        // Report title
        paint.setColor(android.graphics.Color.rgb(30, 58, 138));
        paint.setTextSize(24);
        paint.setFakeBoldText(true);

        canvas.drawText("SMART EXPENSE TRACKER", 40, 55, paint);

        paint.setColor(android.graphics.Color.BLACK);
        paint.setTextSize(17);
        paint.setFakeBoldText(false);

        canvas.drawText("Monthly Expense Report", 40, 90, paint);

        // Financial summary
        y = 140;

        paint.setTextSize(14);

        canvas.drawText(
                "Total Income: Rs. " +
                        String.format(Locale.US, "%.2f", totalIncome),
                40, y, paint
        );

        y += 28;

        canvas.drawText(
                "Total Expenses: Rs. " +
                        String.format(Locale.US, "%.2f", totalExpense),
                40, y, paint
        );

        y += 28;

        canvas.drawText(
                "Monthly Budget: Rs. " +
                        String.format(Locale.US, "%.2f", monthlyBudget),
                40, y, paint
        );

        y += 28;

        canvas.drawText(
                "Remaining Budget: Rs. " +
                        String.format(Locale.US, "%.2f",
                                monthlyBudget - totalExpense),
                40, y, paint
        );

        y += 55;

        // Transaction heading
        paint.setTextSize(17);
        paint.setFakeBoldText(true);
        canvas.drawText("Transaction Details", 40, y, paint);

        y += 20;

        // Draw table header
        paint.setColor(android.graphics.Color.rgb(30, 58, 138));
        canvas.drawRect(40, y, 555, y + 32, paint);

        paint.setColor(android.graphics.Color.WHITE);
        paint.setTextSize(12);
        paint.setFakeBoldText(true);

        canvas.drawText("Type", 48, y + 21, paint);
        canvas.drawText("Category", 140, y + 21, paint);
        canvas.drawText("Amount", 310, y + 21, paint);
        canvas.drawText("Date", 425, y + 21, paint);

        y += 32;

        paint.setTextSize(11);
        paint.setFakeBoldText(false);

        // Transaction rows
        for (Transaction t : currentTransactions) {

            // Create a new page when required
            if (y > 770) {

                paint.setColor(android.graphics.Color.DKGRAY);
                paint.setTextSize(10);
                canvas.drawText(
                        "Page " + pageNumber,
                        270, 820, paint
                );

                pdfDocument.finishPage(page);

                pageNumber++;

                PdfDocument.PageInfo nextPageInfo =
                        new PdfDocument.PageInfo.Builder(
                                pageWidth, pageHeight, pageNumber
                        ).create();

                page = pdfDocument.startPage(nextPageInfo);
                canvas = page.getCanvas();

                y = 60;

                // Repeat table header
                paint.setColor(android.graphics.Color.rgb(30, 58, 138));
                canvas.drawRect(40, y, 555, y + 32, paint);

                paint.setColor(android.graphics.Color.WHITE);
                paint.setTextSize(12);
                paint.setFakeBoldText(true);

                canvas.drawText("Type", 48, y + 21, paint);
                canvas.drawText("Category", 140, y + 21, paint);
                canvas.drawText("Amount", 310, y + 21, paint);
                canvas.drawText("Date", 425, y + 21, paint);

                y += 32;

                paint.setTextSize(11);
                paint.setFakeBoldText(false);
            }

            // Alternate row background
            paint.setColor(android.graphics.Color.rgb(240, 244, 248));

            canvas.drawRect(40, y, 555, y + 30, paint);

            paint.setColor(android.graphics.Color.BLACK);

            String formattedDate =
                    new java.text.SimpleDateFormat(
                            "dd MMM yyyy",
                            Locale.getDefault()
                    ).format(new java.util.Date(t.date));

            canvas.drawText(t.type, 48, y + 20, paint);
            canvas.drawText(t.category, 140, y + 20, paint);

            canvas.drawText(
                    "Rs. " + String.format(Locale.US, "%.2f", t.amount),
                    310, y + 20, paint
            );

            canvas.drawText(formattedDate, 425, y + 20, paint);

            // Row border
            paint.setColor(android.graphics.Color.LTGRAY);
            paint.setStyle(Paint.Style.STROKE);

            canvas.drawRect(40, y, 555, y + 30, paint);

            paint.setStyle(Paint.Style.FILL);

            y += 30;
        }

        // Page number
        paint.setColor(android.graphics.Color.DKGRAY);
        paint.setTextSize(10);

        canvas.drawText(
                "Page " + pageNumber,
                270, 820, paint
        );

        pdfDocument.finishPage(page);

        try {

            File folder = new File(
                    getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS),
                    ""
            );

            if (!folder.exists() && !folder.mkdirs()) {
                throw new IOException("Unable to create PDF folder");
            }

            File file = new File(folder, "Expense_Report.pdf");

            FileOutputStream outputStream =
                    new FileOutputStream(file);

            pdfDocument.writeTo(outputStream);
            outputStream.close();

            Toast.makeText(
                    this,
                    "Professional PDF generated successfully!",
                    Toast.LENGTH_LONG
            ).show();

        } catch (IOException e) {

            Toast.makeText(
                    this,
                    "PDF generation failed!",
                    Toast.LENGTH_SHORT
            ).show();

            e.printStackTrace();

        } finally {
            pdfDocument.close();
        }
    }
    private void sharePdfReport() {

        File file = new File(
                getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS),
                "Expense_Report.pdf"
        );

        if (!file.exists()) {
            Toast.makeText(
                    this,
                    "Please generate the PDF first!",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        Uri pdfUri = FileProvider.getUriForFile(
                this,
                getPackageName() + ".provider",
                file
        );

        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("application/pdf");
        shareIntent.putExtra(Intent.EXTRA_STREAM, pdfUri);
        shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

        startActivity(Intent.createChooser(
                shareIntent,
                "Share Expense Report"
        ));
    }


    // Process Receipt Image using Google ML Kit OCR

    private void processReceiptImage(Uri imageUri) {

        try {
            InputImage image = InputImage.fromFilePath(this, imageUri);

            TextRecognizer recognizer = TextRecognition.getClient(
                    TextRecognizerOptions.DEFAULT_OPTIONS
            );

            recognizer.process(image)

                    .addOnSuccessListener(visionText -> {

                        String extractedText = visionText.getText();
                        String detectedAmount = extractReceiptTotal(extractedText);

                        recognizer.close();

                        LinearLayout layout = new LinearLayout(this);
                        layout.setOrientation(LinearLayout.VERTICAL);
                        layout.setPadding(40, 20, 40, 10);

                        EditText amountInput = new EditText(this);
                        amountInput.setHint("Receipt amount");
                        amountInput.setInputType(
                                android.text.InputType.TYPE_CLASS_NUMBER |
                                        android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
                        );

                        if (detectedAmount != null) {
                            amountInput.setText(detectedAmount);
                        }

                        EditText categoryInput = new EditText(this);
                        categoryInput.setHint("Category (e.g. Shopping)");

                        layout.addView(amountInput);
                        layout.addView(categoryInput);

                        new AlertDialog.Builder(this)
                                .setTitle("Verify Receipt Amount")
                                .setMessage(detectedAmount == null
                                        ? "Total not detected. Enter the amount manually."
                                        : "Please verify the detected amount.")
                                .setView(layout)
                                .setPositiveButton("Confirm", (dialog, which) -> {

                                    String value = amountInput.getText()
                                            .toString().trim();

                                    String category = categoryInput.getText()
                                            .toString().trim();

                                    if (value.isEmpty() || category.isEmpty()) {
                                        Toast.makeText(this,
                                                "Enter amount and category",
                                                Toast.LENGTH_SHORT).show();
                                        return;
                                    }

                                    try {
                                        double money = Double.parseDouble(value);

                                        if (money <= 0) {
                                            Toast.makeText(this,
                                                    "Amount must be greater than zero",
                                                    Toast.LENGTH_SHORT).show();
                                            return;
                                        }

                                        Transaction transaction = new Transaction();
                                        transaction.type = "Expense";
                                        transaction.amount = money;
                                        transaction.category = category;
                                        transaction.date = System.currentTimeMillis();

                                        databaseExecutor.execute(() -> {
                                            transactionDao.insert(transaction);

                                            runOnUiThread(() -> {
                                                loadTransactions();

                                                Toast.makeText(this,
                                                        "Receipt expense saved successfully!",
                                                        Toast.LENGTH_LONG).show();
                                            });
                                        });

                                    } catch (NumberFormatException e) {
                                        Toast.makeText(this,
                                                "Enter a valid amount",
                                                Toast.LENGTH_SHORT).show();
                                    }
                                })
                                .setNegativeButton("Cancel", null)
                                .show();
                    })

                    .addOnFailureListener(e -> {
                        Toast.makeText(this,
                                "OCR failed: " + e.getMessage(),
                                Toast.LENGTH_LONG).show();

                        recognizer.close();
                    });
        } catch (IOException e) {
            Toast.makeText(this,
                    "Unable to read receipt image",
                    Toast.LENGTH_SHORT).show();
        }
    }


    // Extract total amount from receipt text




    private String extractReceiptTotal(String text) {

        if (text == null || text.trim().isEmpty()) {
            return null;
        }

        String lowerText = text.toLowerCase();

        // Find the total amount label
        int start = lowerText.indexOf("total amount");

        if (start == -1) {
            start = lowerText.indexOf("grand total");
        }

        if (start == -1) {
            start = lowerText.indexOf("amount payable");
        }

        if (start == -1) {
            return null;
        }

        // Extract text after the total label
        String section = text.substring(start);

        // Stop at the thank-you message
        int end = section.toLowerCase().indexOf("thank");

        if (end != -1) {
            section = section.substring(0, end);
        }

        // Match monetary amounts with two decimal places
        java.util.regex.Pattern pattern =
                java.util.regex.Pattern.compile(
                        "(?<!\\d)(\\d+(?:,\\d{3})*\\.\\d{2})(?!\\d)"
                );

        java.util.regex.Matcher matcher =
                pattern.matcher(section);

        String total = null;

        // Select the last monetary amount
        while (matcher.find()) {
            total = matcher.group(1).replace(",", "");
        }

        return total;
    }



    @Override
    protected void onDestroy() {
        super.onDestroy();
        databaseExecutor.shutdown();
    }
}
