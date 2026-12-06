package com.kisansetu.service;

import com.kisansetu.dto.RecommendationRequest;
import com.kisansetu.dto.RecommendationResponse;

public interface MlPredictionService {

    /**
     * Predict future modal price for given crop, location, and forecasting horizon.
     * In Phase 3, this invokes the Python scikit-learn regression model.
     */
    Double predictCropPrice(String crop, String district, int forecastMonths);

    /**
     * Predict top crop recommendation based on soil, climate, water, and market signals.
     * In Phase 3, this invokes the Python Random Forest / XGBoost classifier.
     */
    RecommendationResponse recommendCrops(RecommendationRequest request);
}

