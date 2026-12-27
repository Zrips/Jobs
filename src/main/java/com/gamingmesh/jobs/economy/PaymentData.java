package com.gamingmesh.jobs.economy;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.gamingmesh.jobs.Jobs;
import com.gamingmesh.jobs.container.CurrencyLimit;
import com.gamingmesh.jobs.container.CurrencyType;

public class PaymentData {

    private long lastAnnouced = 0L;

    private final java.util.Map<CurrencyType, LimitsData> payments = new HashMap<>();

    private final Map<Integer, LimitsData> jobMoney = new ConcurrentHashMap<>();

    private boolean informed = false;

//    public PaymentData(Long time, Double Payment, Double Points, Double Exp, Long lastAnnouced, boolean Informed) {
//        payments.put(CurrencyType.EXP, new LimitsData(CurrencyType.EXP, time, Exp));
//        payments.put(CurrencyType.MONEY, new LimitsData(CurrencyType.MONEY, time, Payment));
//        payments.put(CurrencyType.POINTS, new LimitsData(CurrencyType.POINTS, time, Points));
//        this.lastAnnouced = lastAnnouced;
//        this.informed = Informed;
//    }

    public PaymentData(CurrencyType type, Double amount) {
        for (CurrencyType one : CurrencyType.values()) {
            if (one != type)
                payments.put(one, new LimitsData(one, 0D));
        }
        payments.put(type, new LimitsData(type, amount));
    }

    public PaymentData() {
        resetLimits();
    }

    public Long getTime(CurrencyType type) {
        return payments.get(type).getPaymentsTime();
    }

    public void setReseted(CurrencyType type, boolean reseted) {
        payments.get(type).setReseted(reseted);
    }

    public boolean isReseted(CurrencyType type) {
        return payments.get(type).isReseted();
    }

    public double getAmount(CurrencyType type) {
        if (type == null)
            return 0D;

        LimitsData data = payments.get(type);
        return data == null ? 0D : (int) (data.getAmount() * 100) / 100D;
    }

    public long getLastAnnounced() {
        return lastAnnouced;
    }

    public boolean isAnnounceTime(int t) {
        if (lastAnnouced + (t * 1000) > System.currentTimeMillis())
            return false;

        setAnnouncementTime();
        return true;
    }

    public void setAnnouncementTime() {
        this.lastAnnouced = System.currentTimeMillis();
    }

    public void addNewAmount(CurrencyType type, Double Payment) {
        addNewAmount(type, Payment, null);
    }

    public void addNewAmount(CurrencyType type, Double Payment, Long time) {

        LimitsData data = new LimitsData(type, Payment);

        data.setPaymentsTime(time == null ? System.currentTimeMillis() : time);

        payments.put(type, data);
    }

    public void addAmount(CurrencyType type, double payment) {
        payments.get(type).addAmount(payment);
    }

    public long getLeftTime(CurrencyType type) {
        return getLeftTime(payments.get(type));
    }

    private static long getLeftTime(LimitsData data) {

        CurrencyLimit limit = Jobs.getGCManager().getLimit(data.getType());
        if (limit.getResetsAt() != null) {
            if (data.getResetsAt() < System.currentTimeMillis())
                return 0L;
            return data.getResetsAt() - System.currentTimeMillis();
        }

        long left = data.getPaymentsTime() + (limit.getTimeLimit() * 1000);
        return left > System.currentTimeMillis() ? left - System.currentTimeMillis() : 0L;
    }

    public boolean isOverLimit(CurrencyType type, int limit) {
        return payments.get(type).getAmount() >= limit;
    }

    public double percentOverLimit(CurrencyType type, int limit) {
        return ((payments.get(type).getAmount() / limit) - 1) * 100;
    }

    public double getRemaining(CurrencyType type, int limit) {
        return limit - payments.get(type).getAmount();
    }

    public boolean isOverTimeLimit(CurrencyType type) {
        if (getLeftTime(type) > 0) {
            return false;
        }
        if (informed)
            informed = false;
        resetLimits();
        return true;
    }

    public void resetLimits() {
        for (CurrencyType type : CurrencyType.values()) {
            addNewAmount(type, 0D);
            setReseted(type, true);
        }
    }

    public void resetLimits(CurrencyType type) {
        addNewAmount(type, 0D);
        setReseted(type, true);
    }

    private LimitsData getJobMoneyData(int jobId) {
        return jobMoney.compute(jobId, (id, data) -> data == null || getLeftTime(data) <= 0 ? new LimitsData(CurrencyType.MONEY, 0D) : data);
    }

    public Map<Integer, LimitsData> getJobMoney() {
        return Collections.unmodifiableMap(jobMoney);
    }

    public double getJobMoney(int jobId) {
        return getJobMoneyData(jobId).getAmount();
    }

    public long getJobMoneyLeftTime(int jobId) {
        return getLeftTime(getJobMoneyData(jobId));
    }

    public void addJobMoney(int jobId, double amount) {
        getJobMoneyData(jobId).addAmount(amount);
    }

    public void setJobMoney(int jobId, double amount, long time) {
        LimitsData data = new LimitsData(CurrencyType.MONEY, amount);
        data.setPaymentsTime(time);
        jobMoney.put(jobId, data);
    }

    public void resetJobMoney() {
        jobMoney.clear();
    }

    public boolean isReachedLimit(CurrencyType type, int money) {
        isOverTimeLimit(type);
        return isOverLimit(type, money);
    }

    public boolean isInformed() {
        return informed;
    }

    public void setInformed(boolean informed) {
        this.informed = informed;
    }
}
