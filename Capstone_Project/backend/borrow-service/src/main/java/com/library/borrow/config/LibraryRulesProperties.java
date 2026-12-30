package com.library.borrow.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
@ConfigurationProperties(prefix = "library")
public class LibraryRulesProperties {

    private int maxActiveLoans = 3;
    private int loanPeriodDays = 14;
    private int maxRenewals = 1;
    private int reservationHoldDays = 2;
    private BigDecimal finePerDay = new BigDecimal("5.00");
    private BigDecimal maxUnpaidFine = new BigDecimal("100.00");

    public int getMaxActiveLoans() {
        return maxActiveLoans;
    }

    public void setMaxActiveLoans(int maxActiveLoans) {
        this.maxActiveLoans = maxActiveLoans;
    }

    public int getLoanPeriodDays() {
        return loanPeriodDays;
    }

    public void setLoanPeriodDays(int loanPeriodDays) {
        this.loanPeriodDays = loanPeriodDays;
    }

    public int getMaxRenewals() {
        return maxRenewals;
    }

    public void setMaxRenewals(int maxRenewals) {
        this.maxRenewals = maxRenewals;
    }

    public int getReservationHoldDays() {
        return reservationHoldDays;
    }

    public void setReservationHoldDays(int reservationHoldDays) {
        this.reservationHoldDays = reservationHoldDays;
    }

    public BigDecimal getFinePerDay() {
        return finePerDay;
    }

    public void setFinePerDay(BigDecimal finePerDay) {
        this.finePerDay = finePerDay;
    }

    public BigDecimal getMaxUnpaidFine() {
        return maxUnpaidFine;
    }

    public void setMaxUnpaidFine(BigDecimal maxUnpaidFine) {
        this.maxUnpaidFine = maxUnpaidFine;
    }
}
