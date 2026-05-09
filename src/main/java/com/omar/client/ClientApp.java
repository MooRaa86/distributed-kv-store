package com.omar.client;

import com.omar.raft.ClientResponse;

import java.util.Scanner;

public class ClientApp {

    public static void main(String[] args) {
        System.out.println("========================================");
        System.out.println("  Distributed KV Store - Client");
        System.out.println("========================================");
        System.out.println("Commands:");
        System.out.println("  PUT <key> <value>");
        System.out.println("  GET <key>");
        System.out.println("  EXIT");
        System.out.println("========================================");

        LeaderRedirectHandler handler = new LeaderRedirectHandler();
        Scanner scanner = new Scanner(System.in);

        while (true) {
            System.out.print("> ");
            String line = scanner.nextLine().trim();
            if (line.isEmpty()) continue;

            String[] parts = line.split("\\s+", 3);
            String cmd = parts[0].toUpperCase();

            if (cmd.equals("EXIT")) {
                System.out.println("Bye!");
                break;
            }

            if (cmd.equals("PUT") && parts.length >= 3) {
                String key = parts[1];
                String value = parts[2];
                try {
                    ClientResponse response = handler.executeWithRedirect(
                            remote -> remote.clientPut(key, value));
                    if (response.isSuccess()) {
                        System.out.println("OK: " + response.getMessage());
                    } else {
                        System.out.println("ERROR: " + response.getMessage());
                    }
                } catch (Exception e) {
                    System.out.println("ERROR: " + e.getMessage());
                }
            } else if (cmd.equals("GET") && parts.length >= 2) {
                String key = parts[1];
                try {
                    ClientResponse response = handler.executeWithRedirect(
                            remote -> remote.clientGet(key));
                    if (response.isSuccess()) {
                        String val = response.getValue();
                        System.out.println("OK: " + (val != null ? val : "(null)"));
                    } else {
                        System.out.println("ERROR: " + response.getMessage());
                    }
                } catch (Exception e) {
                    System.out.println("ERROR: " + e.getMessage());
                }
            } else {
                System.out.println("Unknown command. Use: PUT <key> <value> | GET <key> | EXIT");
            }
        }

        scanner.close();
    }
}
