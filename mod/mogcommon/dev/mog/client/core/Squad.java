package dev.mog.client.core;

import java.util.*;

/**
 * Команда MogLauncher: создаёшь команду, зовёшь игроков, пишешь в командный чат (сообщение начинается с @),
 * говоришь в голосовой группе. Своего сервера нет — всё идёт личными сообщениями /msg с меткой [MOG]T.
 */
public final class Squad {
    private Squad() {}
    public static String name;                       // название команды (null — не в команде)
    public static String leader;
    public static final LinkedHashSet<String> members = new LinkedHashSet<>(); // ники в нижнем регистре
    public static final LinkedHashMap<String, String> invites = new LinkedHashMap<>(); // кто позвал → команда
    public static final ArrayDeque<String[]> log = new ArrayDeque<>(); // {кто, текст} — последние сообщения

    private static String me() { return SkinShare.host == null ? "" : SkinShare.host.me(); }
    private static void msg(String to, String text) { SkinShare.send(to, "[MOG]T " + text, true); }
    public static boolean inSquad() { return name != null; }
    public static boolean isMember(String nick) { return nick != null && members.contains(nick.toLowerCase(Locale.ROOT)); }

    public static void create(String n) {
        n = clean(n); if (n.isEmpty()) n = "Команда " + me();
        name = n; leader = me(); members.clear(); members.add(me());
        Mc.notify("Команда «" + name + "» создана — позови друзей");
    }
    public static void invite(String nick) {
        if (name == null) create(null);
        msg(nick, "I " + name);
        Mc.notify("Приглашение отправлено: " + nick);
    }
    public static void accept(String from) {
        String team = invites.remove(from.toLowerCase(Locale.ROOT));
        if (team == null) return;
        if (name != null) leave();
        name = team; leader = from.toLowerCase(Locale.ROOT); members.clear(); members.add(me()); members.add(leader);
        msg(from, "A " + team);
        Mc.notify("Ты в команде «" + team + "»");
    }
    public static void decline(String from) { invites.remove(from.toLowerCase(Locale.ROOT)); }
    public static void kick(String nick) {
        String l = nick.toLowerCase(Locale.ROOT);
        if (!me().equals(leader) || !members.remove(l)) return;
        msg(nick, "K"); broadcastMembers();
    }
    public static void leave() {
        if (name == null) return;
        for (String m : members) if (!m.equals(me())) msg(m, "L");
        name = null; leader = null; members.clear();
        Mc.notify("Ты вышел из команды");
    }
    public static void chat(String text) {
        if (name == null) { Mc.notify("Ты не в команде: Правый Shift → Команда"); return; }
        text = text.replace('\n', ' ').trim(); if (text.isEmpty()) return;
        if (text.length() > 180) text = text.substring(0, 180);
        for (String m : members) if (!m.equals(me())) msg(m, "C " + text);
        show(me(), text);
    }
    private static void broadcastMembers() {
        String list = String.join(",", members);
        for (String m : members) if (!m.equals(me())) msg(m, "M " + name.replace(' ', '_') + " " + list);
    }
    private static void show(String who, String text) {
        log.addLast(new String[] { who, text }); while (log.size() > 40) log.pollFirst();
        Mc.chatLocal("§d[Команда] §f" + who + "§7: §f" + text);
    }

    /** Пришло «[MOG]T …» от игрока who. */
    public static void receive(String who, String body) {
        String w = who.toLowerCase(Locale.ROOT);
        if (body.isEmpty()) return;
        char t = body.charAt(0); String rest = body.length() > 2 ? body.substring(2).trim() : "";
        switch (t) {
            case 'I' -> { invites.put(w, clean(rest)); Mc.notify(who + " зовёт в команду «" + clean(rest) + "» — Правый Shift → Команда → Принять"); }
            case 'A' -> { if (name != null && me().equals(leader)) { members.add(w); broadcastMembers(); Mc.notify(who + " теперь в команде"); } }
            case 'M' -> {
                if (name == null || !(w.equals(leader) || members.contains(w))) return;
                String[] p = rest.split(" ", 2); if (p.length < 2) return;
                name = p[0].replace('_', ' ');
                members.clear(); for (String m : p[1].split(",")) if (!m.isBlank()) members.add(m.trim());
                if (!members.contains(me())) { name = null; leader = null; members.clear(); }
            }
            case 'L' -> { if (members.remove(w)) { Mc.notify(who + " вышел из команды"); if (me().equals(leader)) broadcastMembers(); } }
            case 'K' -> { if (w.equals(leader)) { name = null; leader = null; members.clear(); Mc.notify("Тебя убрали из команды"); } }
            case 'C' -> { if (members.contains(w)) show(who, rest); }
            default -> {}
        }
    }
    private static String clean(String s) { return s == null ? "" : s.replaceAll("[^\\p{L}\\p{N} _-]", "").trim().replaceAll("\\s+", " "); }
    public static void reset() { invites.clear(); }
}
