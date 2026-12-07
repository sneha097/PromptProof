package com.promptproof.apitests;

/** TestNG groups: CI runs smoke, contract, negative and workflow; hr-assist and ai run locally. */
public final class Groups {

    public static final String SMOKE = "smoke";
    public static final String CONTRACT = "contract";
    public static final String NEGATIVE = "negative";
    public static final String WORKFLOW = "workflow";
    public static final String HR_ASSIST = "hr-assist";
    public static final String AI = "ai";

    private Groups() {
    }
}