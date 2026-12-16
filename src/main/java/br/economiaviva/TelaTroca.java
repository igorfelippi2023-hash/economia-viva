package br.economiaviva;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** Lista de produtos à esquerda; comprar e vender lado a lado à direita. */
public class TelaTroca extends Screen {
    private static final int W = 320, H = 212, LINHAS = 6, ALTURA = 27;
    private final Rede.Troca dados;
    private int escolhido = 0, rolagem = 0;

    public TelaTroca(Rede.Troca dados) {
        super(Text.literal(dados.titulo()));
        this.dados = dados;
    }

    void manter(TelaTroca antiga) {
        if (!antiga.dados.titulo().equals(dados.titulo())) return;
        escolhido = antiga.escolhido;
        rolagem = antiga.rolagem;
    }

    private int x0() { return (width - W) / 2; }
    private int y0() { return (height - H) / 2; }

    private static ItemStack icone(String id) {
        return new ItemStack(Registries.ITEM.get(Identifier.of(id)));
    }

    @Override
    protected void init() {
        int x = x0() + 158, y = y0();
        if (dados.villager().isEmpty()) {
            botao("Voltar", x + 38, y + 160, 80, "lista");
            return;
        }
        botao("-", x + 40, y + 56, 20, "qtd|" + dados.villager() + "|-");
        botao("+", x + 96, y + 56, 20, "qtd|" + dados.villager() + "|+");
        if (dados.produtos().isEmpty()) return;
        String alvo = "|" + dados.villager() + "|" + dados.produtos().get(escolhido).item();
        botao("Comprar", x, y + 160, 76, "comprar" + alvo);
        botao("Vender", x + 80, y + 160, 76, "vender" + alvo);
    }

    private void botao(String texto, int x, int y, int largura, String acao) {
        addDrawableChild(ButtonWidget.builder(Text.literal(texto),
                        b -> ClientPlayNetworking.send(new Rede.Acao(acao)))
                .dimensions(x, y, largura, 20).build());
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int linha = (int) Math.floor((my - y0() - 24) / ALTURA);
        if (mx >= x0() + 4 && mx < x0() + 152 && linha >= 0 && linha < LINHAS
                && linha + rolagem < dados.produtos().size()) {
            escolhido = linha + rolagem;
            clearAndInit();
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        int max = Math.max(0, dados.produtos().size() - LINHAS);
        rolagem = Math.max(0, Math.min(max, rolagem - (int) Math.signum(vertical)));
        return true;
    }

    // Desenhado no fundo para os botões ficarem sempre por cima
    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float delta) {
        super.renderBackground(ctx, mx, my, delta);
        int x = x0(), y = y0();
        ctx.fill(x, y, x + W, y + H, 0xF0202020);
        ctx.fill(x, y, x + W, y + 20, 0xFF3A3A3A);
        ctx.drawCenteredTextWithShadow(textRenderer, title, x + W / 2, y + 6, 0xFFFFD860);

        for (int i = rolagem; i < Math.min(dados.produtos().size(), rolagem + LINHAS); i++) {
            Rede.Prod p = dados.produtos().get(i);
            int ly = y + 24 + (i - rolagem) * ALTURA;
            ctx.fill(x + 4, ly, x + 152, ly + ALTURA - 2, i == escolhido ? 0xFF707070 : 0xFF404040);
            ItemStack item = icone(p.item());
            ctx.drawItem(item, x + 8, ly + 4);
            ctx.drawTextWithShadow(textRenderer, item.getName(), x + 28, ly + 3, 0xFFFFFFFF);
            ctx.drawTextWithShadow(textRenderer, p.precoC() + " moedas", x + 28, ly + 14, 0xFFFFD860);
            String estoque = "x" + p.estoque();
            ctx.drawTextWithShadow(textRenderer, estoque, x + 149 - textRenderer.getWidth(estoque), ly + 14,
                    p.estoque() >= Mercado.NORMAL ? 0xFF70FF70 : 0xFFFF7070);
        }

        ctx.fill(x, y + H - 20, x + W, y + H, 0xFF3A3A3A);
        ctx.drawCenteredTextWithShadow(textRenderer, dados.rodape(), x + W / 2, y + H - 14, 0xFFFFD860);
        if (dados.produtos().isEmpty()) return;

        Rede.Prod p = dados.produtos().get(escolhido);
        ItemStack item = icone(p.item());
        ctx.drawItem(item, x + 228, y + 24);
        ctx.drawCenteredTextWithShadow(textRenderer, item.getName(), x + 236, y + 43, 0xFFFFFFFF);
        ctx.drawCenteredTextWithShadow(textRenderer, "x" + dados.qtd(), x + 236, y + 62, 0xFFFFFFFF);
        coluna(ctx, x + 158, y + 86, "COMPRA", p.precoC(), "Pagar", p.totalC(), 0xFF244A24);
        coluna(ctx, x + 238, y + 86, "VENDA", p.precoV(), "Receber", p.totalV(), 0xFF4A2424);
    }

    private void coluna(DrawContext ctx, int x, int y, String titulo, int preco, String rotulo, int total, int cor) {
        ctx.fill(x, y, x + 76, y + 70, cor);
        ctx.drawCenteredTextWithShadow(textRenderer, titulo, x + 38, y + 5, 0xFFFFFFFF);
        ctx.drawCenteredTextWithShadow(textRenderer, "Preço: " + preco, x + 38, y + 22, 0xFFFFD860);
        ctx.drawCenteredTextWithShadow(textRenderer, rotulo, x + 38, y + 42, 0xFFAAAAAA);
        ctx.drawCenteredTextWithShadow(textRenderer, String.valueOf(total), x + 38, y + 55, 0xFFFFFFFF);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
