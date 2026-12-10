package main.java.util;

public enum DialogMode {
    ALERT(
            false,
            "Peringatan",
            IconPaths.WARNING_ICON_PATH,
            "#D97724",
            1.25,
            "dialog-icon-warn",
            "dialog-badge-warn",
            "Mengerti",
            "btn-primary",
            null,
            null,
            410.0,
            false),
    UPDATE(
            true,
            "Konfirmasi Update Database",
            IconPaths.WARNING_ICON_PATH,
            "#D97724",
            1.25,
            "dialog-icon-warn",
            "dialog-badge-warn",
            "Ya, Update Sekarang",
            "btn-warning",
            IconPaths.CHECK_ICON_PATH,
            "btn-icon-dark",
            430.0,
            false),
    DELETE(
            true,
            "Konfirmasi Hapus Data",
            IconPaths.TRASH_ICON_PATH,
            "#D9321F",
            1.35,
            "dialog-icon-danger",
            "dialog-badge-danger",
            "Ya, Hapus Sekarang",
            "btn-danger",
            IconPaths.TRASH_ICON_PATH,
            "btn-icon-light",
            430.0,
            true);

    private final boolean confirmDialog;
    private final String defaultStageTitle;
    private final String iconPath;
    private final String iconColorHex;
    private final double iconScale;
    private final String iconCircleClass;
    private final String badgeClass;
    private final String primaryButtonText;
    private final String primaryButtonClass;
    private final String primaryIconPath;
    private final String primaryIconClass;
    private final double cardWidth;
    private final boolean useLargeTitle;

    DialogMode(
            boolean confirmDialog,
            String defaultStageTitle,
            String iconPath,
            String iconColorHex,
            double iconScale,
            String iconCircleClass,
            String badgeClass,
            String primaryButtonText,
            String primaryButtonClass,
            String primaryIconPath,
            String primaryIconClass,
            double cardWidth,
            boolean useLargeTitle) {
        this.confirmDialog = confirmDialog;
        this.defaultStageTitle = defaultStageTitle;
        this.iconPath = iconPath;
        this.iconColorHex = iconColorHex;
        this.iconScale = iconScale;
        this.iconCircleClass = iconCircleClass;
        this.badgeClass = badgeClass;
        this.primaryButtonText = primaryButtonText;
        this.primaryButtonClass = primaryButtonClass;
        this.primaryIconPath = primaryIconPath;
        this.primaryIconClass = primaryIconClass;
        this.cardWidth = cardWidth;
        this.useLargeTitle = useLargeTitle;
    }

    public boolean isConfirmDialog() {
        return confirmDialog;
    }

    public String getDefaultStageTitle() {
        return defaultStageTitle;
    }

    public String getIconPath() {
        return iconPath;
    }

    public String getIconColorHex() {
        return iconColorHex;
    }

    public double getIconScale() {
        return iconScale;
    }

    public String getIconCircleClass() {
        return iconCircleClass;
    }

    public String getBadgeClass() {
        return badgeClass;
    }

    public String getPrimaryButtonText() {
        return primaryButtonText;
    }

    public String getPrimaryButtonClass() {
        return primaryButtonClass;
    }

    public String getPrimaryIconPath() {
        return primaryIconPath;
    }

    public String getPrimaryIconClass() {
        return primaryIconClass;
    }

    public double getCardWidth() {
        return cardWidth;
    }

    public boolean isUseLargeTitle() {
        return useLargeTitle;
    }
}