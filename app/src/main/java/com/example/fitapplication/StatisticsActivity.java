package com.example.fitapplication;

import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public class StatisticsActivity extends AppCompatActivity {

    private TextView tvPeriod, tvStepsTotal, tvCaloriesTotal, tvBestDayDate, tvBestDayStats;
    private TextView tabDay, tabMonth, tabYear;

    private String currentPeriod = "week";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_statistics);

        initViews();
        setupTabClicks();
        loadStatistics("week");
    }

    private void initViews() {
        tvPeriod = findViewById(R.id.tv_period);
        tvStepsTotal = findViewById(R.id.tv_steps_total);           // подставь свои ID
        tvCaloriesTotal = findViewById(R.id.tv_calories_total);
        tvBestDayDate = findViewById(R.id.tv_best_day_date);
        tvBestDayStats = findViewById(R.id.tv_best_day_stats);

        tabDay = findViewById(R.id.tab_day);
        tabMonth = findViewById(R.id.tab_month);
        tabYear = findViewById(R.id.tab_year);
    }

    private void setupTabClicks() {
        tabDay.setOnClickListener(v -> loadStatistics("day"));
        tabMonth.setOnClickListener(v -> loadStatistics("month"));
        tabYear.setOnClickListener(v -> loadStatistics("year"));
    }

    private void loadStatistics(String period) {
        currentPeriod = period;
        updateTabAppearance();

        Date startDate = getStartDate(period);
        Date endDate = new Date();

        String startStr = formatDate(startDate);
        String endStr = formatDate(endDate);

        FirebaseFirestore db = FirebaseFirestore.getInstance();
        db.collection("daily_progress")
                // УБИРАЕМ ФИЛЬТР ПО userId — пока показываем ВСЁ!
                .whereGreaterThanOrEqualTo("date", startStr)
                .whereLessThanOrEqualTo("date", endStr)
                .orderBy("date", Query.Direction.DESCENDING)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    if (queryDocumentSnapshots.isEmpty()) {
                        Toast.makeText(this, "Нет данных за этот период", Toast.LENGTH_SHORT).show();
                        clearUI();
                        return;
                    }

                    long totalSteps = 0;
                    long totalCalories = 0;
                    long bestSteps = 0;
                    String bestDate = "Нет данных";

                    for (QueryDocumentSnapshot doc : queryDocumentSnapshots) {
                        Long steps = doc.getLong("steps");
                        Long calories = doc.getLong("calories");
                        String date = doc.getString("date");

                        if (steps != null) totalSteps += steps;
                        if (calories != null) totalCalories += calories;

                        if (steps != null && steps > bestSteps) {
                            bestSteps = steps;
                            bestDate = formatDisplayDate(date);
                        }
                    }

                    updateUI(totalSteps, totalCalories, bestSteps, bestDate, period);
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this, "Нет интернета", Toast.LENGTH_SHORT).show());
    }

    private void updateUI(long totalSteps, long totalCalories, long bestSteps, String bestDate, String period) {
        tvPeriod.setText(getPeriodTitle(period));
        tvStepsTotal.setText(String.format(Locale.getDefault(), "%,d", totalSteps));
        tvCaloriesTotal.setText(String.format(Locale.getDefault(), "%,d", totalCalories));
        tvBestDayDate.setText(bestDate);
        tvBestDayStats.setText(bestSteps + " шагов");
    }

    private void clearUI() {
        tvStepsTotal.setText("0");
        tvCaloriesTotal.setText("0");
        tvBestDayDate.setText("Нет данных");
        tvBestDayStats.setText("0 шагов");
    }

    private void updateTabAppearance() {
        // Сбрасываем все
        tabDay.setBackgroundResource(R.drawable.tab_unselected_left);
        tabMonth.setBackgroundResource(R.drawable.tab_unselected_middle);
        tabYear.setBackgroundResource(R.drawable.tab_unselected_right);

        // Подсвечиваем активную
        if (currentPeriod.equals("day")) {
            tabDay.setBackgroundResource(R.drawable.tab_selected_left);
            tabDay.setTextColor(getResources().getColor(android.R.color.black));
            tabMonth.setTextColor(getResources().getColor(android.R.color.darker_gray));
            tabYear.setTextColor(getResources().getColor(android.R.color.darker_gray));
        } else if (currentPeriod.equals("month")) {
            tabMonth.setBackgroundResource(R.drawable.tab_selected_middle);
            tabMonth.setTextColor(getResources().getColor(android.R.color.black));
            tabDay.setTextColor(getResources().getColor(android.R.color.darker_gray));
            tabYear.setTextColor(getResources().getColor(android.R.color.darker_gray));
        } else if (currentPeriod.equals("year")) {
            tabYear.setBackgroundResource(R.drawable.tab_selected_right);
            tabYear.setTextColor(getResources().getColor(android.R.color.black));
            tabDay.setTextColor(getResources().getColor(android.R.color.darker_gray));
            tabMonth.setTextColor(getResources().getColor(android.R.color.darker_gray));
        }
    }

    private String getPeriodTitle(String period) {
        Calendar cal = Calendar.getInstance();
        SimpleDateFormat dayFormat = new SimpleDateFormat("d MMMM yyyy", new Locale("ru"));
        SimpleDateFormat weekStart = new SimpleDateFormat("d", new Locale("ru"));
        SimpleDateFormat full = new SimpleDateFormat("d MMMM yyyy", new Locale("ru"));

        return switch (period) {
            case "day" -> "Сегодня, " + dayFormat.format(new Date());
            case "week" -> weekStart.format(getStartOfWeek()) + " — " + full.format(new Date());
            case "month" -> cal.getDisplayName(Calendar.MONTH, Calendar.LONG, new Locale("ru")) + " " + cal.get(Calendar.YEAR);
            case "year" -> String.valueOf(cal.get(Calendar.YEAR));
            default -> "";
        };
    }

    private Date getStartDate(String period) {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);

        return switch (period) {
            case "day" -> cal.getTime();
            case "week" -> {
                cal.set(Calendar.DAY_OF_WEEK, cal.getFirstDayOfWeek());
                yield cal.getTime();
            }
            case "month" -> {
                cal.set(Calendar.DAY_OF_MONTH, 1);
                yield cal.getTime();
            }
            case "year" -> {
                cal.set(Calendar.DAY_OF_YEAR, 1);
                yield cal.getTime();
            }
            default -> cal.getTime();
        };
    }

    private Date getStartOfWeek() {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.DAY_OF_WEEK, cal.getFirstDayOfWeek());
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTime();
    }

    private String formatDate(Date date) {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(date);
    }

    private String formatDisplayDate(String isoDate) {
        if (isoDate == null) return "Нет данных";
        try {
            Date date = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).parse(isoDate);
            return new SimpleDateFormat("d MMMM", new Locale("ru")).format(date);
        } catch (Exception e) {
            return isoDate;
        }
    }
}