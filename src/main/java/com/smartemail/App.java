package com.smartemail;

import com.smartemail.ml.Trainer;

import java.io.IOException;


public class App {

    public static void main(String[] args) {
        try {
            Trainer.trainAndSave();
        } catch (IOException e) {
            System.err.println("Error: " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        }
    }
}
