package com.kf20.radar;

/** A verified answer with stats, or "unverified" with a reason. */
public final class Result {
    public final boolean verified;
    public final long finalKills, finalDeaths;
    public final String reason;

    private Result(boolean verified, long finalKills, long finalDeaths, String reason) {
        this.verified = verified;
        this.finalKills = finalKills;
        this.finalDeaths = finalDeaths;
        this.reason = reason;
    }

    static Result of(long kills, long deaths) { return new Result(true, kills, deaths, null); }

    static Result unverified(String reason) { return new Result(false, 0, 0, reason); }

    public double fkdr() {
        return finalDeaths <= 0 ? finalKills : (double) finalKills / finalDeaths;
    }

    public String level(Settings s) {
        double v = Math.round(fkdr() * 100) / 100.0;
        return v >= s.extreme ? "Extreme" : v >= s.high ? "High" : v >= s.medium ? "Medium" : "Low";
    }
}
