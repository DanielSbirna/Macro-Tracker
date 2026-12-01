package com.example.macrotracker.logic;

import com.example.macrotracker.data.RepoCallback;
import com.example.macrotracker.data.repository.TargetMacrosRepository;
import com.example.macrotracker.data.repository.WeightLogRepository;
import com.example.macrotracker.models.TargetMacros;
import com.example.macrotracker.models.User;
import com.example.macrotracker.models.WeightLog;

import java.math.BigDecimal;

public class TargetUpdater {

    private final TargetMacrosRepository targetMacrosRepository;
    private final WeightLogRepository weightLogRepository;

    public TargetUpdater(TargetMacrosRepository targetMacrosRepository,
                         WeightLogRepository weightLogRepository) {
        this.targetMacrosRepository = targetMacrosRepository;
        this.weightLogRepository = weightLogRepository;
    }

    public void recalculate(User user, BigDecimal weightKg, RepoCallback<TargetMacros> callback) {
        TargetMacros target;
        try {
            target = TdeeCalculator.calculate(user, weightKg);
        } catch (RuntimeException e) {
            callback.onError(e);
            return;
        }
        targetMacrosRepository.insertTarget(target, callback);
    }

    public void recalculateFromLatestWeight(User user, RepoCallback<TargetMacros> callback) {
        weightLogRepository.getLatestWeight(new RepoCallback<WeightLog>() {
            @Override
            public void onSuccess(WeightLog latest) {
                if (latest == null) {
                    callback.onError(new IllegalStateException("No weight logged yet"));
                    return;
                }
                recalculate(user, latest.getWeightValue(), callback);
            }

            @Override
            public void onError(Exception e) {
                callback.onError(e);
            }
        });
    }
}
