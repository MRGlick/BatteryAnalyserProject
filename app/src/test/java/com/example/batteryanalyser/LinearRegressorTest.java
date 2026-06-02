package com.example.batteryanalyser;

import static org.junit.Assert.assertEquals;

import android.util.Log;

import junit.framework.TestCase;

import org.junit.Test;



public class LinearRegressorTest {

    static class Vec2 {
        public double x, y, ignrme;

        public Vec2(double x, double y) {
            this.x = x;
            this.y = y;
            this.ignrme = x * x + y * y;
        }
    }

    @Test
    public void addDataAndPredict() {
        LinearRegressor model = new LinearRegressor(0.01);

        Vec2[] data = {
                new Vec2(1, 2),
                new Vec2(2, 3),
                new Vec2(3, 4),
                new Vec2(4, 5),
                new Vec2(5, 6),
                new Vec2(6, 7),
                new Vec2(7, 8),
                new Vec2(8, 9),
                new Vec2(9, 10),
                new Vec2(10, 11)
        };

        model.addData(data);

        model.ignore("ignrme");

        model.train("y");

        model.predict("y");

        System.out.println(model.meanSquaredError());


    }
}