package com.massign.scanner;

import burp.api.montoya.BurpExtension;
import burp.api.montoya.MontoyaApi;
import burp.api.montoya.persistence.PersistedObject;
import com.massign.scanner.burp.ContextMenuFactory;
import com.massign.scanner.hackvertor.HackvertorBridge;
import com.massign.scanner.ui.ExtensionTab;
import com.massign.scanner.vault.VaultManager;
import com.massign.scanner.vault.VaultPersistence;

public class MassignExtension implements BurpExtension {

    @Override
    public void initialize(MontoyaApi api) {
        api.extension().setName("Massign");

        PersistedObject store = api.persistence().extensionData();
        VaultManager vaultManager = new VaultManager();
        vaultManager.addAll(VaultPersistence.load(store));
        vaultManager.addListener(entries -> VaultPersistence.save(store, entries));

        HackvertorBridge hackvertorBridge = new HackvertorBridge(api);
        ExtensionTab tab = new ExtensionTab(api, vaultManager, hackvertorBridge);

        api.userInterface().registerSuiteTab("Massign", tab);
        api.userInterface().registerContextMenuItemsProvider(new ContextMenuFactory(tab.requestSlotReceiver()));

        api.logging().logToOutput("Massign loaded.");
    }
}
