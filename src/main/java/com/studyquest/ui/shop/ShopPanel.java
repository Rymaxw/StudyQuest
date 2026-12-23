package com.studyquest.ui.shop;

import com.studyquest.character.Character;
import com.studyquest.item.Inventory;
import com.studyquest.item.Shop;
import com.studyquest.system.GameController;
import com.studyquest.system.GameState;
import com.studyquest.ui.Panel;
import com.studyquest.ui.Router;
import com.studyquest.ui.common.ItemPresentation;
import com.studyquest.ui.common.SceneBackdrop;
import com.studyquest.ui.common.UiSupport;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TabPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

/** Panel S09: Toko untuk pembelian katalog, penjualan item, perluasan tas, dan upgrade equipment. */
public final class ShopPanel implements Panel {
    private final GameController controller;
    private final StackPane view = new StackPane();
    private final VBox sheet = new VBox(12);
    private final Label summaryLabel = new Label();
    private final Label statusLabel = new Label();
    private final TabPane tabs = new TabPane();

    private final ShopBuyTab buyTab;
    private final ShopSellTab sellTab;
    private final ShopServicesTab servicesTab;

    private boolean syncingTabs;

    public ShopPanel(GameController controller, Router router) {
        this.controller = controller;
        view.setId("shop-panel");
        view.getStyleClass().add("item-panel");
        sheet.getStyleClass().add("paper");
        sheet.setMaxWidth(1160);

        summaryLabel.setId("shop-summary");
        summaryLabel.getStyleClass().add("summary-accent");

        Button backButton = UiSupport.button("Kembali ke markas", "shop-back", router::backToHub);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(16, UiSupport.title("Toko"), spacer, summaryLabel, backButton);
        header.getStyleClass().add("panel-heading");

        buyTab = new ShopBuyTab(
                controller,
                this::setOkStatus,
                this::setErrorStatus,
                preferredBuyIndex -> refreshView(preferredBuyIndex, -1)
        );
        sellTab = new ShopSellTab(
                controller,
                this::ownerWindow,
                this::setOkStatus,
                this::setErrorStatus,
                () -> refreshView(-1, -1)
        );
        servicesTab = new ShopServicesTab(
                controller,
                this::setOkStatus,
                this::setErrorStatus,
                preferredUpgradeIndex -> refreshView(-1, preferredUpgradeIndex)
        );

        tabs.setId("shop-tabs");
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        tabs.getTabs().addAll(buyTab.getTab(), sellTab.getTab(), servicesTab.getTab());
        tabs.getSelectionModel().selectedItemProperty().addListener((obs, oldTab, newTab) -> {
            if (!syncingTabs && oldTab != newTab) {
                sellTab.clearSelection();
                ItemPresentation.clearStatus(statusLabel);
            }
        });
        VBox.setVgrow(tabs, Priority.ALWAYS);

        statusLabel.setId("shop-status");
        statusLabel.setWrapText(true);
        statusLabel.setMinHeight(Region.USE_PREF_SIZE);

        sheet.getChildren().addAll(header, tabs, statusLabel);
        view.getChildren().add(sheet);
        view.getStyleClass().add("scene-items");
        SceneBackdrop.install(view, SceneBackdrop.Art.STUDY, true);
    }

    @Override
    public Parent getView() {
        return view;
    }

    @Override
    public void refresh() {
        ItemPresentation.clearStatus(statusLabel);
        refreshView(-1, -1);
    }

    private void refreshView(int preferredBuyIndex, int preferredUpgradeIndex) {
        GameState state = controller.getState();
        Character character = state != null ? state.getUser().getCharacter() : null;
        if (character == null) {
            summaryLabel.setText("Gold: 0  |  Tas: 0/20  |  Lv 1");
            syncingTabs = true;
            try {
                buyTab.refresh(null, null, -1);
                sellTab.refresh(null);
                servicesTab.refresh(null, -1);
            } finally {
                syncingTabs = false;
            }
            return;
        }

        Inventory inv = character.getInventory();
        Shop shop = state.getShop();
        summaryLabel.setText("Gold: " + inv.getGold()
                + "  |  Tas: " + inv.size() + "/" + inv.getCapacity()
                + "  |  Lv " + character.getLevel());

        syncingTabs = true;
        try {
            buyTab.refresh(character, shop, preferredBuyIndex);
            sellTab.refresh(character);
            servicesTab.refresh(character, preferredUpgradeIndex);
        } finally {
            syncingTabs = false;
        }
    }

    private Window ownerWindow() {
        return view.getScene() != null ? view.getScene().getWindow() : null;
    }

    private void setOkStatus(String message) {
        ItemPresentation.setOkStatus(statusLabel, message);
    }

    private void setErrorStatus(String message) {
        ItemPresentation.setErrorStatus(statusLabel, message);
    }
}
