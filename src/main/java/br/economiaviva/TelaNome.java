package br.economiaviva;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

public class TelaNome extends Screen {
    private final BlockPos pos;
    private TextFieldWidget campo;

    public TelaNome(BlockPos pos) {
        super(Text.literal("Dê um nome para a área"));
        this.pos = pos;
    }

    @Override
    protected void init() {
        campo = new TextFieldWidget(textRenderer, width / 2 - 100, height / 2 - 20, 200, 20, title);
        campo.setMaxLength(32);
        addDrawableChild(campo);
        setInitialFocus(campo);
        addDrawableChild(ButtonWidget.builder(Text.literal("Salvar"), b -> {
            ClientPlayNetworking.send(new Rede.Nome(pos, campo.getText()));
            close();
        }).dimensions(width / 2 - 50, height / 2 + 10, 100, 20).build());
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, height / 2 - 40, 0xFFFFFFFF);
    }
}
