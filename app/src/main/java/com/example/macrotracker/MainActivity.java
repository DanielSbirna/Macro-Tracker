package com.example.macrotracker;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;

import com.example.macrotracker.data.AccountPrefs;
import com.example.macrotracker.data.NotificationPrefs;
import com.example.macrotracker.data.RepoCallback;
import com.example.macrotracker.data.ServiceLocator;
import com.example.macrotracker.logic.TargetUpdater;
import com.example.macrotracker.models.TargetMacros;
import com.example.macrotracker.models.User;
import com.example.macrotracker.models.WeightLog;
import com.example.macrotracker.ui.CompleteAccountBottomDialog;
import com.example.macrotracker.ui.SettingsBottomDialog;
import com.example.macrotracker.util.JwtUtils;
import com.example.macrotracker.util.ReminderScheduler;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.TimeZone;

public class MainActivity extends AppCompatActivity {

    private final ActivityResultLauncher<String> notificationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                NotificationPrefs prefs = new NotificationPrefs(this);
                if (granted) {
                    if (prefs.isNotificationEnabled()) {
                        ReminderScheduler.schedule(this);
                    }
                } else {
                    prefs.setNotificationEnabled(false);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (!ServiceLocator.getInstance(this).authRepository.isLoggedIn()) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(true);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        if (savedInstanceState == null) {
            getSupportFragmentManager()
                    .beginTransaction()
                    .replace(R.id.fragmentContainer, new FragmentHome())
                    .commit();
        }

        setupBottomNav();
        checkAccountCompletion();
        ensureTargetExists();
        checkPendingDeletion();
        requestNotificationPermissionIfNeeded();

        // TEMPORARY — fires ReminderWorker almost immediately for testing. Remove before shipping.
        androidx.work.WorkManager.getInstance(this).enqueue(
                new androidx.work.OneTimeWorkRequest.Builder(
                        com.example.macrotracker.util.ReminderWorker.class).build());
    }

    // If the account is flagged for deletion, make the user choose: restore it or log out.
    private void checkPendingDeletion() {
        ServiceLocator serviceLocator = ServiceLocator.getInstance(this);
        serviceLocator.userProfilesRepository.getProfile(new RepoCallback<User>() {
            @Override
            public void onSuccess(User user) {
                if (user == null || !user.isFlaggedForDeletion()) return;
                runOnUiThread(() -> showRestoreAccountSheet(serviceLocator, user));
            }

            @Override
            public void onError(Exception e) {
                android.util.Log.e("MainActivity", "checkPendingDeletion: profile load failed", e);
            }
        });
    }

    private void showRestoreAccountSheet(ServiceLocator serviceLocator, User user) {
        View sheetView = getLayoutInflater().inflate(R.layout.bottom_dialog_confirm, null);
        com.google.android.material.bottomsheet.BottomSheetDialog dialog =
                new com.google.android.material.bottomsheet.BottomSheetDialog(this);
        dialog.setContentView(sheetView);
        dialog.setCancelable(false); // no back button / outside tap: they must choose
        dialog.setCanceledOnTouchOutside(false);

        String purgeDate = user.getDeletionRequestedAt()
                .plusDays(com.example.macrotracker.data.repository.UserProfilesRepository.DELETION_GRACE_DAYS)
                .atZoneSameInstant(java.time.ZoneId.systemDefault())
                .toLocalDate()
                .format(java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM));

        ((android.widget.TextView) sheetView.findViewById(R.id.confirmTitle))
                .setText(R.string.deletion_pending_title);
        ((android.widget.TextView) sheetView.findViewById(R.id.confirmMessage))
                .setText(getString(R.string.deletion_pending_message, purgeDate));

        // The confirm sheet's two buttons: left = log out (keeps the deletion), right = restore
        android.widget.TextView logOutBtn = sheetView.findViewById(R.id.cancelBtn);
        android.widget.TextView restoreBtn = sheetView.findViewById(R.id.confirmBtn);
        logOutBtn.setText(R.string.log_out);
        restoreBtn.setText(R.string.restore_account);

        logOutBtn.setOnClickListener(v -> {
            dialog.dismiss();
            serviceLocator.authRepository.signOut(new com.example.macrotracker.data.AuthCallback() {
                @Override
                public void onSuccess(String accessToken, String refreshToken) {
                    runOnUiThread(() -> goToLoginAfterSignOut());
                }

                @Override
                public void onError(Exception e) {
                    runOnUiThread(() -> goToLoginAfterSignOut());
                }
            });
        });

        restoreBtn.setOnClickListener(v -> {
            restoreBtn.setEnabled(false);
            serviceLocator.userProfilesRepository.cancelDeletion(new RepoCallback<Void>() {
                @Override
                public void onSuccess(Void result) {
                    runOnUiThread(() -> {
                        dialog.dismiss();
                        android.widget.Toast.makeText(MainActivity.this,
                                R.string.account_restored, android.widget.Toast.LENGTH_LONG).show();
                    });
                }

                @Override
                public void onError(Exception e) {
                    runOnUiThread(() -> {
                        restoreBtn.setEnabled(true);
                        android.widget.Toast.makeText(MainActivity.this,
                                R.string.restore_failed, android.widget.Toast.LENGTH_LONG).show();
                    });
                }
            });
        });

        dialog.show();
    }

    private void goToLoginAfterSignOut() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    // Repairs accounts that finished onboarding but never got daily targets
    private void ensureTargetExists() {
        ServiceLocator serviceLocator = ServiceLocator.getInstance(this);
        serviceLocator.targetMacrosRepository.getLatestTarget(new RepoCallback<TargetMacros>() {
            @Override
            public void onSuccess(TargetMacros latest) {
                if (latest != null) return;
                serviceLocator.userProfilesRepository.getProfile(new RepoCallback<User>() {
                    @Override
                    public void onSuccess(User user) {
                        if (user == null || user.isFlaggedForDeletion()) return;
                        new TargetUpdater(serviceLocator.targetMacrosRepository, serviceLocator.weightLogRepository)
                                .recalculateFromLatestWeight(user, new RepoCallback<TargetMacros>() {
                                    @Override
                                    public void onSuccess(TargetMacros created) {
                                        // screens pick the new target up the next time they load
                                    }

                                    @Override
                                    public void onError(Exception e) {
                                        android.util.Log.e("MainActivity", "Could not create missing targets", e);
                                    }
                                });
                    }

                    @Override
                    public void onError(Exception e) {
                        android.util.Log.e("MainActivity", "ensureTargetExists: profile load failed", e);
                    }
                });
            }

            @Override
            public void onError(Exception e) {
                android.util.Log.e("MainActivity", "ensureTargetExists: target load failed", e);
            }
        });
    }

    // Account completion
    private void checkAccountCompletion() {
        AccountPrefs accountPrefs = new AccountPrefs(this);
        ServiceLocator serviceLocator = ServiceLocator.getInstance(this);

        String userId;
        try {
            userId = JwtUtils.getUserIdFromToken(serviceLocator.tokenStorage.getAccessToken());
        } catch (Exception e) {
            android.util.Log.e("MainActivity", "Could not resolve userId, skipping completion check", e);
            return;
        }

        if (accountPrefs.isAccountCompleted(userId)) return;

        serviceLocator.userProfilesRepository.getProfile(new RepoCallback<User>() {
            @Override
            public void onSuccess(User user) {
                runOnUiThread(() -> {
                    if (user != null) {
                        accountPrefs.setAccountCompleted(userId, true);
                    } else {
                        showCompleteAccountDialog(serviceLocator, accountPrefs, userId);
                    }
                });
            }

            @Override
            public void onError(Exception e) {
                runOnUiThread(() ->
                        android.util.Log.e("MainActivity", "getProfile failed, cannot verify account completion", e));
            }
        });
    }

    private void showCompleteAccountDialog(ServiceLocator serviceLocator, AccountPrefs accountPrefs, String userId) {
        CompleteAccountBottomDialog dialog = new CompleteAccountBottomDialog();
        dialog.setOnAccountCompletedListener((details, onSuccess, onFailure) -> {

            char genderChar = "Male".equals(details.gender) ? 'M' : 'F';

            User user;
            try {
                user = new User(
                        userId,
                        details.name,
                        BigDecimal.valueOf(details.heightCm),
                        LocalDate.parse(details.birthday),
                        genderChar,
                        activityLevelToMultiplier(details.activityLevel),
                        "main",
                        TimeZone.getDefault().getID(),
                        null
                );
            } catch (IllegalArgumentException e) {
                onFailure.run();
                return;
            }

            serviceLocator.userProfilesRepository.insertProfile(user, new RepoCallback<User>() {
                @Override
                public void onSuccess(User createdUser) {
                    WeightLog initialWeight = new WeightLog(
                            null,
                            userId,
                            BigDecimal.valueOf(details.weightKg),
                            LocalDate.now()
                    );

                    serviceLocator.weightLogRepository.insertWeight(initialWeight, new RepoCallback<WeightLog>() {
                        @Override
                        public void onSuccess(WeightLog loggedWeight) {
                            accountPrefs.setAccountCompleted(userId, true);
                            new TargetUpdater(serviceLocator.targetMacrosRepository, serviceLocator.weightLogRepository).recalculate(createdUser, loggedWeight.getWeightValue(), new RepoCallback<TargetMacros>() {
                                @Override
                                public void onSuccess(TargetMacros target) {
                                    runOnUiThread(onSuccess::run);
                                }
                                @Override
                                public void onError(Exception e) {
                                    // profile exists; ensureTargetExists() retries on the next launch
                                    android.util.Log.e("MainActivity", "Could not create missing targets", e);
                                    runOnUiThread(onSuccess::run);
                                }
                            });
                        }

                        @Override
                        public void onError(Exception e) {
                            accountPrefs.setAccountCompleted(userId, true);
                            runOnUiThread(onSuccess::run);
                        }
                    });
                }
                @Override
                public void onError(Exception e) {
                    runOnUiThread(onFailure::run);
                }
            });
        });
        dialog.show(getSupportFragmentManager(), "complete_account");
    }

    private static BigDecimal activityLevelToMultiplier(String label) {
        switch (label) {
            case "Sedentary": return new BigDecimal("1.2");
            case "Lightly active": return new BigDecimal("1.375");
            case "Moderately active": return new BigDecimal("1.55");
            case "Very active": return new BigDecimal("1.725");
            default: throw new IllegalArgumentException("Unknown activity level: " + label);
        }
    }

    // Notifications
    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
            }
        }
    }

    // Bottom nav
    private void setupBottomNav() {
        findViewById(R.id.navHome).setOnClickListener(v -> {
            showFragment(new FragmentHome());
            setNavSelected(v);
        });
        findViewById(R.id.navFoodLog).setOnClickListener(v -> {
            showFragment(new FoodLogFragment());
            setNavSelected(v);
        });

        setNavSelected(findViewById(R.id.navHome));

        View addButton = findViewById(R.id.addButton);
        if (addButton != null) {
            addButton.setOnClickListener(v -> {
                AddDrawerFragment addDrawer = new AddDrawerFragment();
                addDrawer.show(getSupportFragmentManager(), "AddDrawerFragment");
            });
        }

        findViewById(R.id.navAssistant).setOnClickListener(v -> {
            showFragment(new AssistantFragment());
            setNavSelected(v);
        });

        findViewById(R.id.navAccount).setOnClickListener(v -> {
            ServiceLocator serviceLocator = ServiceLocator.getInstance(this);
            showFragment(AccountFragment.newInstance(
                    serviceLocator.userProfilesRepository,
                    serviceLocator.authRepository,
                    serviceLocator.weightLogRepository));
            setNavSelected(v);
        });
    }

    private void setNavSelected(View selected) {
        ImageButton[] navButtons = {
                findViewById(R.id.navHome), findViewById(R.id.navFoodLog),
                findViewById(R.id.navAssistant), findViewById(R.id.navAccount)
        };
        for (ImageButton btn : navButtons) {
            if (btn != null) {
                boolean isSelected = btn == selected;
                btn.setBackgroundResource(isSelected ? R.drawable.bg_nav_selected : android.R.color.transparent);
                if (isSelected) {
                    btn.setColorFilter(android.graphics.Color.WHITE);
                } else {
                    btn.clearColorFilter();
                }
            }
        }
    }

    private void showFragment(Fragment fragment) {
        Fragment current = getSupportFragmentManager().findFragmentById(R.id.fragmentContainer);
        if (current != null && current.getClass().equals(fragment.getClass())) return;
        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.fragmentContainer, fragment)
                .commit();
    }

    public void navigateToAssistant() {
        showFragment(new AssistantFragment());
        setNavSelected(findViewById(R.id.navAssistant));
    }
}