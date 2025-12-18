package com.example.fitapplication;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.fitness.Fitness;
import com.google.android.gms.fitness.FitnessOptions;
import com.google.android.gms.fitness.data.DataSet;
import com.google.android.gms.fitness.data.DataType;
import com.google.android.gms.fitness.data.Field;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class HomeFragment extends Fragment {

    private static final int GOAL_STEPS = 10000;
    private static final int GOAL_CALORIES = 2000;
    private static final long SAVE_INTERVAL_MS = 10 * 60 * 1000L;

    private ProgressBar mishkaProgress, stepsProgressBar, caloriesProgressBar;
    private TextView progressText;
    private ImageButton profileBtn, settingsBtn;
    private Button statisticButton, leaderbordBtn, achivmentsBtn;

    private int currentSteps = 0;
    private int currentCalories = 0;
    private int totalPercent = 0;

    private final Handler autoSaveHandler = new Handler(Looper.getMainLooper());
    private Runnable autoSaveRunnable;

    private static final FitnessOptions fitnessOptions = FitnessOptions.builder()
            .addDataType(DataType.TYPE_STEP_COUNT_DELTA, FitnessOptions.ACCESS_READ)
            .addDataType(DataType.TYPE_CALORIES_EXPENDED, FitnessOptions.ACCESS_READ)
            .build();

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_home, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        initViews(view);
        setupClickListeners();

        setupGoogleFitAndLoadData();
        startAutoSave();
    }

    private void initViews(View view) {
        mishkaProgress = view.findViewById(R.id.mishkaProgress);
        stepsProgressBar = view.findViewById(R.id.stepsProgressBar);
        caloriesProgressBar = view.findViewById(R.id.caloriesProgressBar);
        progressText = view.findViewById(R.id.progressText);

        profileBtn = view.findViewById(R.id.profileBtn);
        settingsBtn = view.findViewById(R.id.settingsBtn);
        statisticButton = view.findViewById(R.id.statisticButton);
        leaderbordBtn = view.findViewById(R.id.leaderbordBtn);
        achivmentsBtn = view.findViewById(R.id.achivmentsBtn);
    }

    private void setupClickListeners() {
        profileBtn.setOnClickListener(v -> startActivity(new android.content.Intent(requireContext(), ProfileActivity.class)));
        settingsBtn.setOnClickListener(v -> startActivity(new android.content.Intent(requireContext(), SettingsActivity.class)));
        leaderbordBtn.setOnClickListener(v -> startActivity(new android.content.Intent(requireContext(), LeaderboardActivity.class)));
        achivmentsBtn.setOnClickListener(v -> startActivity(new android.content.Intent(requireContext(), AchievementsActivity.class)));
        statisticButton.setOnClickListener(v -> startActivity(new android.content.Intent(requireContext(), StatisticsActivity.class)));
    }

    private void setupGoogleFitAndLoadData() {
        GoogleSignInAccount account = GoogleSignIn.getLastSignedInAccount(requireActivity());

        if (account == null || !GoogleSignIn.hasPermissions(account, fitnessOptions)) {
            // Принудительно просим разрешения
            GoogleSignIn.requestPermissions(
                    this,
                    9001,
                    account,
                    fitnessOptions
            );
            updateOverallProgress(); // пока 0
            return;
        }

        loadFitnessData(account);
    }

    private void loadFitnessData(GoogleSignInAccount account) {
        // === ШАГИ ===
        Fitness.getHistoryClient(requireActivity(), account)
                .readDailyTotal(DataType.TYPE_STEP_COUNT_DELTA)
                .addOnSuccessListener(dataSet -> {
                    int steps = getSafeSteps(dataSet);
                    currentSteps = steps;
                    Toast.makeText(requireContext(), "Шаги сегодня: " + steps, Toast.LENGTH_SHORT).show(); // ОТЛАДКА
                    updateStepsProgress(steps);
                    updateOverallProgress();
                })
                .addOnFailureListener(e -> {
                    currentSteps = 0;
                    updateStepsProgress(0);
                    updateOverallProgress();
                });

        // === КАЛОРИИ ===
        Fitness.getHistoryClient(requireActivity(), account)
                .readDailyTotal(DataType.TYPE_CALORIES_EXPENDED)
                .addOnSuccessListener(dataSet -> {
                    int calories = getSafeCalories(dataSet);
                    currentCalories = calories;
                    updateCaloriesProgress(calories);
                    updateOverallProgress();
                })
                .addOnFailureListener(e -> {
                    currentCalories = 0;
                    updateCaloriesProgress(0);
                    updateOverallProgress();
                });
    }

    private int getSafeSteps(DataSet dataSet) {
        if (dataSet == null || dataSet.isEmpty()) return 0;
        var dp = dataSet.getDataPoints();
        if (dp.isEmpty()) return 0;
        var value = dp.get(0).getValue(Field.FIELD_STEPS);
        return value != null ? value.asInt() : 0;
    }

    private int getSafeCalories(DataSet dataSet) {
        if (dataSet == null || dataSet.isEmpty()) return 0;
        var dp = dataSet.getDataPoints();
        if (dp.isEmpty()) return 0;
        var value = dp.get(0).getValue(Field.FIELD_CALORIES);
        return value != null ? (int) value.asFloat() : 0;
    }

    private void updateStepsProgress(int steps) {
        int safeSteps = Math.max(0, Math.min(steps, GOAL_STEPS * 3)); // защита от багов
        stepsProgressBar.setMax(GOAL_STEPS);
        android.animation.ObjectAnimator.ofInt(stepsProgressBar, "progress", safeSteps)
                .setDuration(1400).start();
    }

    private void updateCaloriesProgress(int calories) {
        int safeCalories = Math.max(0, Math.min(calories, GOAL_CALORIES * 3));
        caloriesProgressBar.setMax(GOAL_CALORIES);
        android.animation.ObjectAnimator.ofInt(caloriesProgressBar, "progress", safeCalories)
                .setDuration(1400).start();
    }

    private void updateOverallProgress() {
        double stepsP = currentSteps * 100.0 / GOAL_STEPS;
        double calP = currentCalories * 100.0 / GOAL_CALORIES;
        totalPercent = Math.min((int) (0.7 * stepsP + 0.3 * calP), 100);

        progressText.setText("ПРОГРЕСС " + totalPercent + "%");
        mishkaProgress.setProgress(totalPercent, true);

        saveTodayProgress();
    }

    private void startAutoSave() {
        autoSaveRunnable = () -> {
            saveTodayProgress();
            autoSaveHandler.postDelayed(autoSaveRunnable, SAVE_INTERVAL_MS);
        };
        autoSaveHandler.post(autoSaveRunnable);
    }

    private void saveTodayProgress() {
        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(new Date());
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        String userId = user != null ? user.getUid() : "guest_" + System.currentTimeMillis();

        Map<String, Object> data = new HashMap<>();
        data.put("userId", userId);
        data.put("displayName", user != null && user.getDisplayName() != null ? user.getDisplayName() : "Гость");
        data.put("date", today);
        data.put("steps", currentSteps);
        data.put("calories", currentCalories);
        data.put("progressPercent", totalPercent);
        data.put("updatedAt", FieldValue.serverTimestamp());

        FirebaseFirestore.getInstance()
                .collection("daily_progress")
                .document(today)
                .set(data, SetOptions.merge());
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (autoSaveHandler != null && autoSaveRunnable != null) {
            autoSaveHandler.removeCallbacks(autoSaveRunnable);
        }
    }
}