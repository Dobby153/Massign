package com.massign.scanner.burp;

import burp.api.montoya.http.message.HttpRequestResponse;
import burp.api.montoya.http.message.requests.HttpRequest;
import burp.api.montoya.ui.contextmenu.ContextMenuEvent;
import burp.api.montoya.ui.contextmenu.ContextMenuItemsProvider;
import com.massign.scanner.ui.RequestSlotReceiver;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ContextMenuFactory implements ContextMenuItemsProvider {

    private final RequestSlotReceiver requestSlotReceiver;

    public ContextMenuFactory(RequestSlotReceiver requestSlotReceiver) {
        this.requestSlotReceiver = requestSlotReceiver;
    }

    @Override
    public List<Component> provideMenuItems(ContextMenuEvent event) {
        Optional<HttpRequest> request = resolveRequest(event);
        if (request.isEmpty()) {
            return List.of();
        }

        List<Component> items = new ArrayList<>();

        JMenuItem singleRequestItem = new JMenuItem("Send to Massign (Single)");
        singleRequestItem.addActionListener(e -> requestSlotReceiver.setSingleRequest(request.get()));
        items.add(singleRequestItem);

        int stepCount = requestSlotReceiver.multipleStepCount();
        for (int i = 0; i < stepCount; i++) {
            int stepIndex = i;
            JMenuItem stepItem = new JMenuItem("Send to Massign (Multiple → " + ordinal(i + 1) + " step)");
            stepItem.addActionListener(e -> requestSlotReceiver.setMultipleStepRequest(stepIndex, request.get()));
            items.add(stepItem);
        }

        return items;
    }

    private static String ordinal(int n) {
        if (n % 100 >= 11 && n % 100 <= 13) {
            return n + "th";
        }
        return switch (n % 10) {
            case 1 -> n + "st";
            case 2 -> n + "nd";
            case 3 -> n + "rd";
            default -> n + "th";
        };
    }

    private Optional<HttpRequest> resolveRequest(ContextMenuEvent event) {
        if (event.messageEditorRequestResponse().isPresent()) {
            return Optional.of(event.messageEditorRequestResponse().get().requestResponse().request());
        }
        List<HttpRequestResponse> selected = event.selectedRequestResponses();
        if (!selected.isEmpty()) {
            return Optional.of(selected.get(0).request());
        }
        return Optional.empty();
    }
}
