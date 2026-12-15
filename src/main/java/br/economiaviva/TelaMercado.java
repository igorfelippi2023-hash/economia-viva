package br.economiaviva;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public class TelaMercado extends Screen {
    private final Rede.Status status;
    private int pagina = 0;

    public TelaMercado(Rede.Status status) {
        super(Text.literal("Mercado: " + status.nome()));
        this.status = status;
    }

    private int porPagina() {
        return Math.max(1, (height - 100) / 18);
    }

    @Override
    protected void init() {
        int paginas = Math.max(1, (status.linhas().size() + porPagina() - 1) / porPagina());
        pagina = Math.min(pagina, paginas - 1);
        addDrawableChild(ButtonWidget.builder(Text.literal("<"), b -> pagina = (pagina + paginas - 1) % paginas)
                .dimensions(width / 2 - 100, height - 30, 30, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Atualizar"),
                        b -> ClientPlayNetworking.send(new Rede.Pedir()))
                .dimensions(width / 2 - 50, height - 30, 100, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal(">"), b -> pagina = (pagina + 1) % paginas)
                .dimensions(width / 2 + 70, height - 30, 30, 20).build());
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);
        int x = width / 2 - 130;
        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, 8, 0xFFFFD860);
        ctx.drawCenteredTextWithShadow(textRenderer, status.resumo(), width / 2, 19, 0xFFFFFFFF);
        ctx.drawTextWithShadow(textRenderer, "Item", x + 22, 30, 0xFFAAAAAA);
        ctx.drawTextWithShadow(textRenderer, "Estoque", x + 130, 30, 0xFFAAAAAA);
        ctx.drawTextWithShadow(textRenderer, "Preço", x + 180, 30, 0xFFAAAAAA);
        ctx.drawTextWithShadow(textRenderer, "Por min", x + 225, 30, 0xFFAAAAAA);
        int y = 42;
        int fim = Math.min(status.linhas().size(), (pagina + 1) * porPagina());
        for (int i = pagina * porPagina(); i < fim; i++) {
            Rede.Linha l = status.linhas().get(i);
            ItemStack stack = new ItemStack(Registries.ITEM.get(Identifier.of(l.item())));
            ctx.drawItem(stack, x, y);
            ctx.drawTextWithShadow(textRenderer, stack.getName(), x + 22, y + 4, 0xFFFFFFFF);
            ctx.drawTextWithShadow(textRenderer, String.valueOf(l.estoque()), x + 130, y + 4, 0xFFFFFFFF);
            int cor = l.pct() > 0 ? 0xFFFF6060 : l.pct() < 0 ? 0xFF60FF60 : 0xFFFFFFFF;
            ctx.drawTextWithShadow(textRenderer, (l.pct() > 0 ? "+" : "") + l.pct() + "%", x + 180, y + 4, cor);
            ctx.drawTextWithShadow(textRenderer, l.fluxo(), x + 225, y + 4, 0xFFAAAAAA);
            y += 18;
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
