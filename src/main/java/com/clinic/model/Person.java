package com.clinic.model;

/**
 * Abstract superclass representing any person in the clinic domain.
 * Demonstrates Abstraction and Encapsulation; specialized by Doctor and Patient.
 */
public abstract class Person {

    private String firstName;
    private String lastName;
    private String email;
    private String phone;

    protected Person() {
    }

    protected Person(String firstName, String lastName, String email, String phone) {
        this.firstName = firstName;
        this.lastName = lastName;
        this.email = email;
        this.phone = phone;
    }

    public String getFullName() {
        String first = firstName == null ? "" : firstName.trim();
        String last = lastName == null ? "" : lastName.trim();
        return (first + " " + last).trim();
    }

    /**
     * Polymorphic summary describing this person's role within the clinic.
     */
    public abstract String getRoleSummary();

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }
}
