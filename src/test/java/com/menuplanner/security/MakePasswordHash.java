package com.menuplanner.security;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.Optional;
import java.util.Scanner;

/** Run this by hand to turn a password into a hash for the database. It saves nothing. */
public class MakePasswordHash {

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        System.out.print("Name: ");
        String name = in.nextLine();
        System.out.print("Email: ");
        String email = in.nextLine();
        System.out.print("New password (it will show on screen): ");
        String password = in.nextLine();

        Optional<String> problem = PasswordRules.problemWith(password, name, email);
        if (problem.isPresent()) {
            System.out.println("Not strong enough: " + problem.get());
        } else {
            System.out.println("Hash: " + new BCryptPasswordEncoder().encode(password));
        }
    }
}