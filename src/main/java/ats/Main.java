package ats;

import ats.controller.SystemController;
import ats.persistence.Database;
import ats.ui.Console;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;

public class Main {
    // The SQLite database file, created in the folder the app is run from
    private static final String DATABASE_FILE = "ats.db";

    public static void main(String[] args) {
        PrintStream out = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        Scanner in = new Scanner(System.in, StandardCharsets.UTF_8);

        try (Database db = new Database(DATABASE_FILE)) {
            Console console = new Console(new SystemController(db), in, out);
            console.printBanner();
            // CSV files given on the command line are imported in order
            // (availability first, then booked appointments, then the waiting list)
            for (String csv : args) {
                console.preload(csv);
            }
            console.run();
        }
    }
}
