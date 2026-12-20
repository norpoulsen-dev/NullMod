package dev.nullmod.client;

import dev.nullmod.NullActionPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public class NullScreen extends Screen {

    public NullScreen() {
        super(Text.literal("Null Menu"));
    }

    @Override
    protected void init() {
        int w = 200, h = 20, x = this.width / 2 - w / 2;
        int y = this.height / 2 - 70;

        add("Get Totem of Null", NullActionPayload.GET_TOTEM, x, y, w, h);
        add("Spawn 1 Null member", NullActionPayload.MEMBER_1, x, y + 24, w, h);
        add("Spawn 10 Null members", NullActionPayload.MEMBER_10, x, y + 48, w, h);
        add("Spawn 1 General", NullActionPayload.GENERAL, x, y + 72, w, h);
        add("Spawn 1 Commander", NullActionPayload.COMMANDER, x, y + 96, w, h);
        add("Remove my Null army", NullActionPayload.CLEAR, x, y + 120, w, h);
    }

    private void add(String label, int action, int x, int y, int w, int h) {
        this.addDrawableChild(ButtonWidget.builder(Text.literal(label),
                button -> ClientPlayNetworking.send(new NullActionPayload(action)))
                .dimensions(x, y, w, h).build());
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
