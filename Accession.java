package com.library;

import java.math.BigDecimal;
import java.time.LocalDate;

public class Accession {
    public Integer accessionId;
    public String accessionNo;
    public LocalDate dateReceived;
    public String location;
    public Integer copies;
    public String subject;
    public String callNo;
    public String author;
    public String title;
    public String bibliography;
    public String classNo;
    public String isbn;
    public String copyright;
    public String edition;
    public String vols;
    public Integer pages;
    public String sourceOfFund;
    public BigDecimal price;
    public String publisher;
    public Integer pubYear;
    public String remarks;
    public String course;
    public String strand;
    public String grade;
    public String quarter;
    public BigDecimal penalty;
    public String educationLevel; // e.g. COLLEGE or SENIOR_HIGH

    // Optional: raw image bytes stored in DB (PostgreSQL BYTEA column).
    public byte[] photo;

    // Optional second photo (max 2 photos per book).
    public byte[] photo2;
}
