package br.economiaviva;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

public class TelaCelular extends Screen {
    private static final int W = 200, H = 220, LINHAS = 8, ALTURA = 20;
    private static final String[] ABAS = {"Preços", "Gráfico", "Mapa", "Aldeões"};
    private static int aba = 0, item = 0;
    private int rolagem = 0, jx, jz;
    private String vila = "";
    private final List<String[]> precos = new ArrayList<>(), vilas = new ArrayList<>(), aldeoes = new ArrayList<>();

    public TelaCelular(List<String> dados) {
        super(Text.literal("Celular"));
        for (String linha : dados) {
            String[] a = linha.split("\\|", -1);
            switch (a[0]) {
                case "T" -> vila = a[1];
                case "J" -> {
                    jx = Integer.parseInt(a[1]);
                    jz = Integer.parseInt(a[2]);
                }
                case "P" -> precos.add(a);
                case "V" -> vilas.add(a);
                case "A" -> aldeoes.add(a);
                default -> {}
            }
        }
    }

    private int x0() { return (width - W) / 2; }
    private int y0() { return (height - H) / 2; }

    @Override
    protected void init() {
        for (int i = 0; i < ABAS.length; i++) {
            int n = i;
            addDrawableChild(ButtonWidget.builder(Text.literal(ABAS[i]), b -> {
                aba = n;
                rolagem = 0;
            }).dimensions(x0() + 4 + i * 48, y0() + H - 24, 47, 20).build());
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int linha = (int) Math.floor((my - y0() - 30) / ALTURA);
        if (mx >= x0() + 6 && mx < x0() + W - 6 && linha >= 0 && linha < LINHAS) {
            int i = linha + rolagem;
            if (aba == 0 && i < precos.size()) {
                item = i;
                aba = 1;
                return true;
            }
            if (aba == 3 && i < aldeoes.size()) {
                ClientPlayNetworking.send(new Rede.Acao("ver|" + aldeoes.get(i)[1]));
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        int total = aba == 0 ? precos.size() : aldeoes.size();
        rolagem = Math.max(0, Math.min(Math.max(0, total - LINHAS), rolagem - (int) Math.signum(vertical)));
        return true;
    }

    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float delta) {
        super.renderBackground(ctx, mx, my, delta);
        int x = x0(), y = y0();
        ctx.fill(x - 4, y - 8, x + W + 4, y + H + 4, 0xFF111111);
        ctx.fill(x, y, x + W, y + H, 0xFF1E2A38);
        ctx.fill(x + W / 2 - 14, y - 5, x + W / 2 + 14, y - 2, 0xFF444444);
        ctx.drawCenteredTextWithShadow(textRenderer, vila, x + W / 2, y + 6, 0xFFFFD860);
        ctx.drawCenteredTextWithShadow(textRenderer, "- " + ABAS[aba] + " -", x + W / 2, y + 17, 0xFFAAAAAA);
        switch (aba) {
            case 0 -> listaPrecos(ctx, x, y + 30);
            case 1 -> grafico(ctx, x, y + 30);
            case 2 -> mapa(ctx, x + W / 2, y + 112);
            default -> {
                for (int i = rolagem; i < Math.min(aldeoes.size(), rolagem + LINHAS); i++) {
                    int ly = y + 30 + (i - rolagem) * ALTURA;
                    ctx.fill(x + 6, ly, x + W - 6, ly + ALTURA - 2, 0xFF33475C);
                    ctx.drawTextWithShadow(textRenderer, aldeoes.get(i)[2], x + 10, ly + 5, 0xFFFFFFFF);
                }
            }
        }
    }

    private ItemStack icone(String id) {
        return new ItemStack(Registries.ITEM.get(Identifier.of(id)));
    }

    private void listaPrecos(DrawContext ctx, int x, int y) {
        for (int i = rolagem; i < Math.min(precos.size(), rolagem + LINHAS); i++) {
            String[] p = precos.get(i);
            int ly = y + (i - rolagem) * ALTURA;
            ctx.fill(x + 6, ly, x + W - 6, ly + ALTURA - 2, 0xFF33475C);
            ItemStack s = icone(p[1]);
            ctx.drawItem(s, x + 8, ly + 1);
            ctx.drawTextWithShadow(textRenderer, s.getName(), x + 28, ly + 5, 0xFFFFFFFF);
            String preco = p[2] + " moedas";
            ctx.drawTextWithShadow(textRenderer, preco, x + W - 10 - textRenderer.getWidth(preco), ly + 5, 0xFFFFD860);
        }
    }

    private void grafico(DrawContext ctx, int x, int y) {
        if (item >= precos.size()) return;
        String[] p = precos.get(item);
        ItemStack s = icone(p[1]);
        ctx.drawItem(s, x + 8, y);
        ctx.drawTextWithShadow(textRenderer, s.getName(), x + 28, y, 0xFFFFFFFF);
        ctx.drawTextWithShadow(textRenderer, p[2] + " moedas | estoque " + p[3], x + 28, y + 10, 0xFFFFD860);
        ctx.fill(x + 10, y + 26, x + W - 10, y + 140, 0xFF0D141C);
        String[] h = p[4].split(",");
        if (h.length < 2) {
            ctx.drawCenteredTextWithShadow(textRenderer, "Ainda sem histórico", x + W / 2, y + 70, 0xFFAAAAAA);
            ctx.drawCenteredTextWithShadow(textRenderer, "(espere 2 minutos na vila)", x + W / 2, y + 82, 0xFF777777);
            return;
        }
        int[] v = new int[h.length];
        int max = 1;
        for (int i = 0; i < h.length; i++) {
            v[i] = Integer.parseInt(h[i]);
            max = Math.max(max, v[i]);
        }
        int cor = v[v.length - 1] > v[0] ? 0xFFFF6060 : 0xFF60FF60;
        for (int i = 1; i < v.length; i++) {
            linha(ctx, x + 14 + (i - 1) * 170 / (v.length - 1), y + 134 - v[i - 1] * 100 / max,
                    x + 14 + i * 170 / (v.length - 1), y + 134 - v[i] * 100 / max, cor);
        }
        ctx.drawTextWithShadow(textRenderer, "máx " + max, x + 14, y + 29, 0xFFAAAAAA);
    }

    private void linha(DrawContext ctx, int x1, int y1, int x2, int y2, int cor) {
        int passos = Math.max(1, Math.max(Math.abs(x2 - x1), Math.abs(y2 - y1)));
        for (int i = 0; i <= passos; i++) {
            int px = x1 + (x2 - x1) * i / passos, py = y1 + (y2 - y1) * i / passos;
            ctx.fill(px, py, px + 2, py + 2, cor);
        }
    }

    /** Norte para cima; você é o ponto branco. */
    private void mapa(DrawContext ctx, int cx, int cy) {
        ctx.fill(cx - 90, cy - 78, cx + 90, cy + 78, 0xFF2F5D34);
        double alcance = 200;
        for (String[] v : vilas) {
            alcance = Math.max(alcance, Math.max(Math.abs(Integer.parseInt(v[2]) - jx), Math.abs(Integer.parseInt(v[3]) - jz)));
        }
        for (String[] v : vilas) {
            int dx = Integer.parseInt(v[2]) - jx, dz = Integer.parseInt(v[3]) - jz;
            int px = cx + (int) (dx * 70 / alcance), py = cy + (int) (dz * 70 / alcance);
            ctx.fill(px - 3, py - 3, px + 3, py + 3, 0xFFFFD860);
            String rotulo = v[1].replace("Vila ", "").replace("da ", "").split(" ")[0]
                    + " " + (int) Math.sqrt((double) dx * dx + (double) dz * dz) + "m";
            ctx.drawCenteredTextWithShadow(textRenderer, rotulo, px, py + 5, 0xFFFFFFFF);
        }
        ctx.fill(cx - 2, cy - 2, cx + 2, cy + 2, 0xFFFFFFFF);
        ctx.drawTextWithShadow(textRenderer, "N", cx - 3, cy - 76, 0xFFFFFFFF);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
