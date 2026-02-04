package com.library;

import java.sql.SQLException;
import java.time.LocalDate;
import java.math.BigDecimal;
import java.util.List;

public class BorrowDetailsController {
    public BorrowDao.BorrowTransactionDetails getBorrowDetails(long borrowId) throws SQLException {
        BorrowDao dao = new BorrowDao();
        return dao.getBorrowDetails(borrowId);
    }

    public int updateDueDateForBorrowItem(long borrowItemId, LocalDate newDue) throws SQLException {
        BorrowDao dao = new BorrowDao();
        return dao.updateDueDateForBorrowItem(borrowItemId, newDue);
    }

    public int updateBorrowTransactionDate(long borrowId, LocalDate newDate) throws SQLException {
        BorrowDao dao = new BorrowDao();
        return dao.updateBorrowTransactionDate(borrowId, newDate);
    }

    public int updateBorrowTransactionInfo(long borrowId,
                                           String borrowerId,
                                           String borrowerName,
                                           String borrowerType,
                                           String borrowerContactNo,
                                           String borrowerEmail) throws SQLException {
        BorrowDao dao = new BorrowDao();
        return dao.updateBorrowTransactionInfo(borrowId, borrowerId, borrowerName, borrowerType, borrowerContactNo, borrowerEmail);
    }

    public int deleteBorrowItem(long borrowItemId) throws SQLException {
        BorrowDao dao = new BorrowDao();
        return dao.deleteBorrowItem(borrowItemId);
    }

    public int deleteBorrowTransaction(long borrowId) throws SQLException {
        BorrowDao dao = new BorrowDao();
        return dao.deleteBorrowTransaction(borrowId);
    }

    public long addItemToBorrow(long borrowId, BorrowDao.BorrowItemInput in) throws SQLException {
        BorrowDao dao = new BorrowDao();
        return dao.addItemToBorrow(borrowId, in);
    }

    public BigDecimal computePenaltyForBorrowItem(long borrowItemId, BigDecimal perDay) throws SQLException {
        BorrowDao dao = new BorrowDao();
        return dao.computePenaltyForBorrowItem(borrowItemId, perDay);
    }

    public int updateReturnForBorrowItem(long borrowItemId, String status, String notes) throws SQLException {
        BorrowDao dao = new BorrowDao();
        return dao.updateReturnForBorrowItem(borrowItemId, status, notes);
    }

    public void recordFeeForBorrowItem(long borrowItemId, BigDecimal amount, boolean paid, String paidBy) throws SQLException {
        BorrowDao dao = new BorrowDao();
        dao.recordFeeForBorrowItem(borrowItemId, amount, paid, paidBy);
    }

    public void recordPaymentForBorrowItem(long borrowItemId, BigDecimal amount, String paidBy) throws SQLException {
        BorrowDao dao = new BorrowDao();
        dao.recordPaymentForBorrowItem(borrowItemId, amount, paidBy);
    }

    public List<BorrowDao.BorrowPaymentRecord> getPaymentsForBorrowItem(long borrowItemId) throws SQLException {
        BorrowDao dao = new BorrowDao();
        return dao.getPaymentsForBorrowItem(borrowItemId);
    }

    public java.math.BigDecimal getBorrowItemFeeAmount(long borrowItemId) throws SQLException {
        BorrowDao dao = new BorrowDao();
        return dao.getFeeAmountForBorrowItem(borrowItemId);
    }

    public void deletePayment(long paymentId) throws SQLException {
        BorrowDao dao = new BorrowDao();
        dao.deletePayment(paymentId);
    }

    public int countActiveTransactions() throws SQLException {
        BorrowDao dao = new BorrowDao();
        return dao.countActiveTransactions();
    }

    public int countOverdueItems() throws SQLException {
        BorrowDao dao = new BorrowDao();
        return dao.countOverdueItems();
    }

    public java.math.BigDecimal sumOutstandingFees() throws SQLException {
        BorrowDao dao = new BorrowDao();
        return dao.sumOutstandingFees();
    }

    public java.math.BigDecimal sumPaidFees() throws SQLException {
        BorrowDao dao = new BorrowDao();
        return dao.sumPaidFees();
    }

    public java.util.List<BorrowDao.OverdueBorrowerRecord> getTopOverdueBorrowers(int limit) throws SQLException {
        BorrowDao dao = new BorrowDao();
        return dao.getTopOverdueBorrowers(limit);
    }

    public java.util.List<BorrowDao.RecentPaymentRecord> getRecentPayments(int limit) throws SQLException {
        BorrowDao dao = new BorrowDao();
        return dao.getRecentPayments(limit);
    }

    public java.util.List<BorrowDao.BorrowTransactionSummary> listRecentTransactions(int limit) throws SQLException {
        BorrowDao dao = new BorrowDao();
        return dao.listRecentTransactions(limit);
    }
}
