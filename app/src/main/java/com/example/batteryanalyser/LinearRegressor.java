package com.example.batteryanalyser;

import java.lang.reflect.Field;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class LinearRegressor {

    private Map<String, ArrayList<Object>> data;
    private Map<String, Double> means; // useful for computations
    private Map<String, Double> coeffs;
    private Set<String> ignore;
    private double bias, learning_rate;
    private int row_count, column_count;
    private double[] last_y_pred;
    private String last_target_column;

    private final double EPSILON = 0.001;
    public LinearRegressor() {
        this.data = new HashMap<>();
        this.row_count = 0;
        this.column_count = 0;
        this.learning_rate = 0.01;
        this.means = new HashMap<>();
        this.ignore = new HashSet<>();
    }

    public LinearRegressor(double learning_rate) {
        this();
        this.learning_rate = learning_rate;
    }

    private boolean isNumberType(Class<?> t) {
        return Number.class.isAssignableFrom(t)  // boxed number classes
                || t == byte.class
                || t == short.class
                || t == int.class
                || t == long.class
                || t == float.class
                || t == double.class;
    }

    private void updateMeans() {
        if (row_count == 0) {
            means = new HashMap<>();
            return;
        }

        for (String col : data.keySet()) {
            double sum = 0;
            for (int r = 0; r < row_count; r++) {
                sum += ((Number)data.get(col).get(r)).doubleValue();
            }
            means.put(col, sum / row_count);
        }
    }

    public <T> void addData(T[] stuff) {
        for (T thing : stuff) {
            Class<?> c = thing.getClass();

            for (Field f : c.getDeclaredFields()) {
                f.setAccessible(true);

                Class<?> type = f.getType();
                boolean is_number = isNumberType(type);

                if (!is_number) {
                    throw new RuntimeException("Can't add non-numeric data to linear regressor!");
                }

                String field_name = f.getName();
                Object value;
                try {
                    value = f.get(thing);
                } catch (Exception e) {
                    throw new RuntimeException(e.getMessage());
                }

                if (!data.containsKey(field_name)) {
                    data.put(field_name, new ArrayList<>());
                    column_count += 1;
                }
                data.get(field_name).add(value);
            }
        }
        row_count += stuff.length;

        updateMeans();
    }

    public <T> void clearData() {
        this.data = new HashMap<>();
        column_count = 0;
        row_count = 0;
        means = new HashMap<>();
    }
    public <T> void setData(T[] stuff) {
        clearData();
        addData(stuff);
    }

    public Set<String> getRelevantCols() {
        Set<String> s = new HashSet<>(data.keySet());
        s.removeAll(ignore);
        return s;
    }
    public void initCoeffs() {
        coeffs = new HashMap<>();
        for (String s : getRelevantCols()) {
            coeffs.put(s, 1.0);
        }
        bias = 0;
    }

    public double predictIdx(String target_column, int idx, boolean unbias) {
        if (coeffs == null) {
            throw new RuntimeException("This model's coefficients weren't initialized.'");
        }

        double pred = 0;

        for (String key : coeffs.keySet()) {
            if (key.equals(target_column)) continue;
            // we are a trillion percent sure that the object is a number

            double coeff = coeffs.get(key);
            double x = ((Number)data.get(key).get(idx)).doubleValue();
            if (unbias) x -= means.get(key);

            pred += x * coeff;
        }
        if (bias > 0) {
            System.out.println("Bias: " + bias);
        }
        pred += bias;
        return pred;
    }
    public double[] predict(String target_column) {
        // Predict the target column of the current data using the feature column.

        if (coeffs == null) {
            throw new RuntimeException("This model's coefficients weren't initialized.'");
        }

        double[] predictions = new double[row_count];
        for (int i = 0; i < row_count; i++) {

            predictions[i] = predictIdx(target_column, i,false);
        }

        last_y_pred = predictions;
        last_target_column = target_column;

        return predictions;
    }

    public double meanSquaredError() {
        double res = 0;

        for (int i = 0; i < last_y_pred.length; i++) {
            double y_test = ((Number)data.get(last_target_column).get(i)).doubleValue();
            double y_pred = last_y_pred[i];

            res += (y_pred - y_test) * (y_pred - y_test);
        }

        return res;
    }

    public void ignore(String col) {
        if (!data.containsKey(col)) return;
        ignore.add(col);
        initCoeffs();
    }

    public void unignore(String col) {
        if (!ignore.contains(col)) return;
        ignore.remove(col);
        initCoeffs();
    }

    public void train(String target_column) {

        int feature_count = getFeatureCount();

        initCoeffs();

        // calculate current error(?)
        // calculate gradients
        // nudge weights by gradients

        int N = row_count;

        // L'(wn) = (2/N) * sum(xn(yp - yi)) ----> if this is negative, increase w, if this is positive, decrease w

        double learning_rate = this.learning_rate * 32;
        predict(target_column);
        double MSE = meanSquaredError();
        int iter;

        // First, learn the slope without regarding the bias
        outer: for (iter = 0; iter < 100000; iter++) {

            for (String col : coeffs.keySet()) {
                if (col.equals(target_column)) continue;
                double coeff = coeffs.get(col);

                double gradient = 0;
                for (int r = 0; r < row_count; r++) {
                    double y_pred = predictIdx(target_column, r, true);
                    double xn = ((Number)data.get(col).get(r)).doubleValue() - means.get(col);
                    double y = ((Number)data.get(target_column).get(r)).doubleValue() - means.get(target_column);
                    gradient += (2.0 * xn/N) * (y_pred - y);
                }
                double new_coeff = coeff - gradient * learning_rate;
                if (Double.isNaN(new_coeff)) throw new RuntimeException("New coefficient is NaN. Gradient: " + gradient + ", Old coefficient: " + coeff + ", Iteration: " + iter);

                coeffs.put(col, new_coeff);
            }

            if (learning_rate > this.learning_rate + EPSILON) learning_rate /= 2;

            predict(target_column);
            double new_MSE = meanSquaredError();
            if (Math.abs(new_MSE - MSE) < EPSILON) break;
            MSE = new_MSE;
        }

        /*
         Compute bias:
         we want: L'(b) = 0
         we know: L'(b) = (2/N) * sum(wxi + b - yi)
         so: (2/N) * sum(wxi + b - yi) = 0
         sum()/N = avg, so: 2 * avg(wxi + b - yi) = 0 -> avg(wxi + b - yi) = 0
         avg is linear: avg(a + b) = avg(a) + avg(b), so: avg(wxi) + avg(b) - avg(yi) = 0
         plug constants: w*avg(xi) + b - avg(yi) = 0
         solve for b: b = avg(yi) - w*avg(xi)
        */

        double mean_pred = 0;
        for (String col : coeffs.keySet()) {
            if (col.equals(target_column)) continue;
            mean_pred += means.get(col) * coeffs.get(col);
        }
        double avg_yi = means.get(target_column);

        this.bias = avg_yi - mean_pred;

    }

    public int getRowCount() {
        return row_count;
    }

    public int getFeatureCount() {
        return column_count - 1 - ignore.size();
    }

    public int getColumnCount() {
        return column_count;
    }

    public void printData() {
        System.out.println("Maybe someday i'll print the data.");
    }

    public Map<String, Double> getCoeffs() {
        return coeffs;
    }

}
