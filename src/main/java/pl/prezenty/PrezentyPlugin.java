package pl.prezenty;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;

public final class PrezentyPlugin extends JavaPlugin {

    private Magazyn magazyn;
    private Gui gui;
    private Otwieranie otwieranie;

    @Override
    public void onEnable() {
        magazyn = new Magazyn(this);
        magazyn.wczytaj();
        gui = new Gui(this, magazyn);
        otwieranie = new Otwieranie(this, magazyn);
        getServer().getPluginManager().registerEvents(gui, this);
        getServer().getPluginManager().registerEvents(otwieranie, this);
    }

    @Override
    public void onDisable() {
        // nagrody z trwajacych animacji nie moga przepasc
        if (otwieranie != null) otwieranie.zakonczWszystkie();
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getOpenInventory().getTopInventory().getHolder() instanceof Gui.Widok) p.closeInventory();
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("prezenty.admin")) {
            info(sender, "Nie masz uprawnien.", NamedTextColor.RED);
            return true;
        }
        if (args.length == 0) {
            if (sender instanceof Player p) gui.otworzMenu(p);
            else info(sender, "Z konsoli: /prezent daj <gracz|*> <1-3> [ilosc]", NamedTextColor.YELLOW);
            return true;
        }
        if (!args[0].equalsIgnoreCase("daj") || args.length < 3) return false;

        int poziom = liczba(args[2]);
        int ilosc = args.length > 3 ? liczba(args[3]) : 1;
        if (poziom < 1 || poziom > Magazyn.POZIOMY || ilosc < 1 || ilosc > 64) {
            info(sender, "Poziom: 1-3, ilosc: 1-64.", NamedTextColor.RED);
            return true;
        }

        List<Player> cele = new ArrayList<>();
        if (args[1].equals("*")) {
            cele.addAll(Bukkit.getOnlinePlayers());
        } else {
            Player p = Bukkit.getPlayerExact(args[1]);
            if (p != null) cele.add(p);
        }
        if (cele.isEmpty()) {
            info(sender, "Nie ma takiego gracza online.", NamedTextColor.RED);
            return true;
        }
        for (Player p : cele) {
            magazyn.dajPrezent(p, poziom, ilosc);
            info(p, "Otrzymales swiateczny prezent! Kliknij nim prawym na ziemi.", NamedTextColor.GREEN);
        }
        info(sender, "Rozdano prezent " + poziom + " x" + ilosc + " (graczy: " + cele.size() + ").", NamedTextColor.GREEN);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("prezenty.admin")) return List.of();
        List<String> opcje = new ArrayList<>();
        if (args.length == 1) opcje.add("daj");
        else if (args.length == 2) {
            opcje.add("*");
            Bukkit.getOnlinePlayers().forEach(p -> opcje.add(p.getName()));
        } else if (args.length == 3) opcje.addAll(List.of("1", "2", "3"));
        String start = args[args.length - 1].toLowerCase();
        opcje.removeIf(o -> !o.toLowerCase().startsWith(start));
        return opcje;
    }

    static void info(CommandSender kto, String tekst, NamedTextColor kolor) {
        kto.sendMessage(Component.text("[Prezenty] ", NamedTextColor.GOLD).append(Component.text(tekst, kolor)));
    }

    private static int liczba(String s) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
