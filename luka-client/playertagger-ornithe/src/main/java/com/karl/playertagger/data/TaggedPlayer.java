package com.karl.playertagger.data;

public class TaggedPlayer {
    private String name;
    private String uuid;
    private String gameMode;
    private String customInfo;
    private String colorCode;
    private String icon;
    private String category;
    private int threatLevel;
    private long addedTime;
    private boolean isShared;

    public TaggedPlayer() {
    }

    public TaggedPlayer(String name, String gameMode, String customInfo, String colorCode, String icon, String category, int threatLevel, boolean isShared) {
        this.name = name;
        this.gameMode = gameMode == null ? "" : gameMode.trim();
        this.customInfo = customInfo == null ? "" : customInfo.trim();
        this.colorCode = colorCode == null || colorCode.isEmpty() ? "\u00a7c" : colorCode;
        this.icon = icon == null ? "" : icon.trim();
        this.category = category == null || category.isEmpty() ? "Custom" : category;
        this.threatLevel = threatLevel < 1 ? 1 : Math.min(threatLevel, 5);
        this.addedTime = System.currentTimeMillis();
        this.isShared = isShared;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getUuid() {
        return this.uuid;
    }

    public void setUuid(String uuid) {
        this.uuid = uuid;
    }

    public String getGameMode() {
        return this.gameMode == null ? "" : this.gameMode;
    }

    public void setGameMode(String gameMode) {
        this.gameMode = gameMode == null ? "" : gameMode.trim();
    }

    public String getCustomInfo() {
        return this.customInfo == null ? "" : this.customInfo;
    }

    public void setCustomInfo(String customInfo) {
        this.customInfo = customInfo == null ? "" : customInfo.trim();
    }

    public String getColorCode() {
        return this.colorCode == null ? "\u00a7c" : this.colorCode;
    }

    public void setColorCode(String colorCode) {
        this.colorCode = colorCode;
    }

    public String getIcon() {
        return this.icon == null ? "" : this.icon;
    }

    public void setIcon(String icon) {
        this.icon = icon;
    }

    public String getCategory() {
        return this.category == null ? "Custom" : this.category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public int getThreatLevel() {
        return this.threatLevel;
    }

    public void setThreatLevel(int threatLevel) {
        this.threatLevel = threatLevel;
    }

    public long getAddedTime() {
        return this.addedTime;
    }

    public void setAddedTime(long addedTime) {
        this.addedTime = addedTime;
    }

    public boolean isShared() {
        return this.isShared;
    }

    public void setShared(boolean shared) {
        this.isShared = shared;
    }

    public String getFormattedBadge() {
        StringBuilder content = new StringBuilder();
        if (this.gameMode != null && !this.gameMode.trim().isEmpty()) {
            content.append(this.gameMode.trim());
        }
        if (this.customInfo != null && !this.customInfo.trim().isEmpty()) {
            if (content.length() > 0) {
                content.append(" \u2022 ");
            }
            content.append(this.customInfo.trim());
        }
        if (content.length() == 0) {
            if (this.icon != null && !this.icon.trim().isEmpty()) {
                return this.colorCode + "[" + this.icon.trim() + "]\u00a7r";
            }
            return "";
        }
        StringBuilder sb = new StringBuilder();
        sb.append(this.colorCode).append("[");
        if (this.icon != null && !this.icon.trim().isEmpty()) {
            sb.append(this.icon.trim()).append(" ");
        }
        sb.append((CharSequence) content).append("]\u00a7r");
        return sb.toString();
    }

    public String getFormattedName() {
        return this.getColorCode() + this.name + "\u00a7r";
    }

    public String getTabPrefix() {
        if (this.icon != null && !this.icon.trim().isEmpty()) {
            return this.getColorCode() + "[" + this.icon.trim() + "] ";
        }
        return this.getColorCode();
    }
}
