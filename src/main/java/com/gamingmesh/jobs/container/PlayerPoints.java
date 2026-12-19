package com.gamingmesh.jobs.container;

import java.util.UUID;

public class PlayerPoints {

    private double current = 0D;
    private volatile double total = 0D;
    private int dbId = 0;
    private UUID owner = null;

    public PlayerPoints() {
    }

    public PlayerPoints(double points, double total) {
	this.current = points;
	this.total = total;
    }

    public void addPoints(double points) {
	current += points;
	total += points;
	updateTop();
    }

    public void setPoints(double points) {
	current = points;
	if (current > total)
	    total = current;
	updateTop();
    }

    public void takePoints(double points) {
	current -= points;
    }

    public boolean havePoints(double points) {
	return current >= points;
    }

    public double getCurrentPoints() {
	return current;
    }

    public double getTotalPoints() {
	return total;
    }

    public void setTotalPoints(double total) {
	this.total = total;
	updateTop();
    }

    public int getDbId() {
	return dbId;
    }

    public void setDbId(int dbId) {
	this.dbId = dbId;
    }

    /**
     * Sets the player this points data belongs to, used to keep {@link JobsPointsTop} up to date
     */
    public void setOwner(UUID owner) {
	this.owner = owner;
	// Fresh instances should not override existing records with empty data
	if (total > 0)
	    updateTop();
    }

    private void updateTop() {
	if (owner != null)
	    JobsPointsTop.updateGlobalTop(owner, this);
    }
}
