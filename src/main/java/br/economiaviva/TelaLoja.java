package br.economiaviva;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** Tela única para troca, banco e celular. */
public class TelaLoja extends Screen {
    private final Rede.Tela dados;
    int pagina;

    public TelaLoja(Rede.Tela dados, int pagina) {
        super(Text.literal(dados.titulo()));
        this.dados = dados;
        this.pagina = pagina;
    }

    boolean mesma(Rede.Tela outra) {
        return outra.titulo().equals(dados.titulo());
    }

    private int porPagina() {
        return Math.max(1, (height - 80) / 24);
    }

    private int fim() {
        return Math.min(dados.linhas().size(), (pagina + 1) * porPagina());
    }

    @Override
    protected void init() {
        int x = width / 2 - 160;
        for (int i = pagina * porPagina(); i < fim(); i++) {
            Rede.Opcao o = dados.linhas().get(i);
            int y = 40 + (i - pagina * porPagina()) * 24;
            botao(o.botaoA(), o.acaoA(), x + 200, y);
            botao(o.botaoB(), o.acaoB(), x + 262, y);
        }
        if (dados.linhas().size() > porPagina()) {
            addDrawableChild(ButtonWidget.builder(Text.literal("Mais >"), b -> {
                pagina = fim() >= dados.linhas().size() ? 0 : pagina + 1;
                clearAndInit();
            }).dimensions(width / 2 - 30, height - 28, 60, 20).build());
        }
    }

    private void botao(String texto, String acao, int x, int y) {
        if (texto.isEmpty()) return;
        addDrawableChild(ButtonWidget.builder(Text.literal(texto),
                        b -> ClientPlayNetworking.send(new Rede.Acao(acao)))
                .dimensions(x, y, 58, 20).build());
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, 8, 0xFFFFD860);
        ctx.drawCenteredTextWithShadow(textRenderer, dados.sub(), width / 2, 22, 0xFFFFFFFF);
        int x = width / 2 - 160;
        for (int i = pagina * porPagina(); i < fim(); i++) {
            Rede.Opcao o = dados.linhas().get(i);
            int y = 40 + (i - pagina * porPagina()) * 24;
            if (o.item().isEmpty()) {
                ctx.drawTextWithShadow(textRenderer, o.texto(), x, y + 6, 0xFFFFFFFF);
                continue;
            }
            ItemStack stack = new ItemStack(Registries.ITEM.get(Identifier.of(o.item())));
            ctx.drawItem(stack, x, y + 2);
            ctx.drawTextWithShadow(textRenderer, stack.getName(), x + 20, y + 1, 0xFFFFFFFF);
            ctx.drawTextWithShadow(textRenderer, o.texto(), x + 20, y + 11, 0xFFAAAAAA);
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
