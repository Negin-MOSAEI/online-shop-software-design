
package org.example.cli;

import org.example.model.entity.User;
import org.example.model.vo.Address;
import org.example.service.UserService;

import java.util.Optional;

public class UserCli {

    private final UserService userService;
    private final InputReader input;
    private final ConsolePrinter printer;

    public UserCli(UserService userService,
                   InputReader input,
                   ConsolePrinter printer) {
        this.userService = userService;
        this.input = input;
        this.printer = printer;
    }

    public void showMenu() {
        boolean running = true;

        while (running) {
            printer.printTitle("User Account");
            printer.printMenuItem(1, "Register");
            printer.printMenuItem(2, "Login");
            printer.printMenuItem(3, "Logout");
            printer.printMenuItem(4, "Forgot Password");
            printer.printMenuItem(5, "View Profile");
            printer.printMenuItem(6, "Edit Profile");
            printer.printMenuItem(7, "Manage Addresses");
            printer.printMenuItem(0, "Back");

            try {
                switch (input.readInt("Choose an option: ")) {
                    case 1:
                        register();
                        break;
                    case 2:
                        login();
                        break;
                    case 3:
                        logout();
                        break;
                    case 4:
                        requestPasswordReset();
                        break;
                    case 5:
                        viewProfile();
                        break;
                    case 6:
                        editProfile();
                        break;
                    case 7:
                        manageAddresses();
                        break;
                    case 0:
                        running = false;
                        break;
                    default:
                        printer.printError("Invalid menu option.");
                }
            } catch (RuntimeException e) {
                printer.printError(e.getMessage());
            }
        }
    }

    private void register() {
        userService.register(
                input.readLine("Full name: "),
                input.readLine("Email (optional): "),
                input.readLine("Phone (optional): "),
                input.readLine("Password: ")
        );

        printer.printSuccess("Account created. Please log in.");
    }

    private void login() {
        User user = userService.login(
                input.readLine("Email or phone number: "),
                input.readLine("Password: ")
        );

        printer.printSuccess("Welcome, " + user.getFullName() + ".");
    }

    private void logout() {
        userService.logout();
        printer.printSuccess("Logged out.");
    }

    private void requestPasswordReset() {
        Optional<String> token = userService.requestPasswordReset(
                input.readLine("Email or phone number: ")
        );

        if (token.isEmpty()) {
            printer.printMessage(
                    "If the account exists, a reset request has been created."
            );
            return;
        }

        boolean demoMode = Boolean.parseBoolean(
                System.getenv("DEMO_MODE"));

        if (!demoMode) {
            printer.printMessage(
                    "If the account exists, a reset request has been created."
            );
            return;
        }

        printer.printMessage("Demo reset token: " + token.get());

        userService.resetPassword(
                token.get(),
                input.readLine("New password: ")
        );

        printer.printSuccess("Password changed.");
    }
    private void viewProfile() {
        User user = userService.getCurrentUser();

        printer.printTitle("Profile");
        printer.printMessage("ID: " + user.getId());
        printer.printMessage("Name: " + user.getFullName());

        String email = user.getContactInfo().getEmail();
        String phone = user.getContactInfo().getPhoneNumber();

        printer.printMessage(
                "Email: " + (email == null ? "Not provided" : email)
        );

        printer.printMessage(
                "Phone: " + (phone == null ? "Not provided" : phone)
        );
    }

    private void editProfile() {
        User user = userService.getCurrentUser();

        String fullName = input.readLine("New full name: ");

        String emailInput = input.readLine(
                "New email (Enter to keep, - to remove): "
        );

        String phoneInput = input.readLine(
                "New phone (Enter to keep, - to remove): "
        );

        String email;

        if (emailInput.isBlank()) {
            email = user.getContactInfo().getEmail();
        } else if (emailInput.equals("-")) {
            email = null;
        } else {
            email = emailInput;
        }

        String phone;

        if (phoneInput.isBlank()) {
            phone = user.getContactInfo().getPhoneNumber();
        } else if (phoneInput.equals("-")) {
            phone = null;
        } else {
            phone = phoneInput;
        }

        userService.updateProfile(fullName, email, phone);

        printer.printSuccess("Profile updated.");
    }

    private void manageAddresses() {
        boolean running = true;

        while (running) {
            printer.printTitle("Address Management");
            printer.printMenuItem(1, "View Addresses");
            printer.printMenuItem(2, "Add Address");
            printer.printMenuItem(3, "Update Address");
            printer.printMenuItem(4, "Remove Address");
            printer.printMenuItem(5, "Set Default Address");
            printer.printMenuItem(0, "Back");

            try {
                switch (input.readInt("Choose an option: ")) {
                    case 1:
                        viewAddresses();
                        break;
                    case 2:
                        addAddress();
                        break;
                    case 3:
                        updateAddress();
                        break;
                    case 4:
                        userService.removeAddress(
                                input.readLine("Address ID: ")
                        );
                        printer.printSuccess("Address removed.");
                        break;
                    case 5:
                        userService.setDefaultAddress(
                                input.readLine("Address ID: ")
                        );
                        printer.printSuccess("Default address changed.");
                        break;
                    case 0:
                        running = false;
                        break;
                    default:
                        printer.printError("Invalid menu option.");
                }
            } catch (RuntimeException e) {
                printer.printError(e.getMessage());
            }
        }
    }

    private void viewAddresses() {
        var addresses = userService.getCurrentUser().getAddresses();

        if (addresses.isEmpty()) {
            printer.printMessage("No addresses found.");
            return;
        }

        for (Address address : addresses) {
            printer.printSeparator();

            printer.printMessage(
                    address.getId()
                            + " | " + address.getTitle()
                            + " | " + address.getCity()
                            + " | " + address.getStreet()
                            + " | default=" + address.isDefaultAddress()
            );
        }
    }

    private Address readAddress(String id, boolean isDefault) {
        return new Address(
                id,
                input.readLine("Title: "),
                input.readLine("Recipient: "),
                input.readLine("Province: "),
                input.readLine("City: "),
                input.readLine("Street: "),
                input.readLine("Postal code (10 digits): "),
                input.readLine("Phone (Iranian mobile): "),
                isDefault
        );
    }

    private void addAddress() {
        String id = input.readLine("Address ID: ");

        userService.addAddress(readAddress(id, false));

        printer.printSuccess("Address added.");
    }

    private void updateAddress() {
        String id = input.readLine("Address ID: ");

        Address existing = userService.getCurrentUser().getAddress(id);

        userService.updateAddress(
                readAddress(id, existing.isDefaultAddress())
        );

        printer.printSuccess("Address updated.");
    }
}


