package server;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public class WorldState {

    private final Map<String, ClientHandler> online = new ConcurrentHashMap<String, ClientHandler>();
    private final Map<Integer, CopyOnWriteArrayList<String>> areaPlayers =
            new ConcurrentHashMap<Integer, CopyOnWriteArrayList<String>>();

    public void enter(ClientHandler handler, int area) {
        online.put(handler.account(), handler);
        handler.player().setArea(area);
        listOf(area).add(handler.account());
    }

    public void leave(ClientHandler handler) {
        online.remove(handler.account());
        int area = handler.player().area();
        CopyOnWriteArrayList<String> list = areaPlayers.get(area);
        if (list != null) {
            list.remove(handler.account());
        }
    }

    public int move(ClientHandler handler, int toArea) {
        int fromArea = handler.player().area();
        if (fromArea == toArea) {
            return fromArea;
        }
        CopyOnWriteArrayList<String> oldList = areaPlayers.get(fromArea);
        if (oldList != null) {
            oldList.remove(handler.account());
        }
        handler.player().setArea(toArea);
        listOf(toArea).add(handler.account());
        return fromArea;
    }

    public ClientHandler handlerOf(String account) {
        return online.get(account);
    }

    public boolean isOnline(String account) {
        return online.containsKey(account);
    }

    public int onlineCount() {
        return online.size();
    }

    public List<String> accountsIn(int area) {
        CopyOnWriteArrayList<String> list = areaPlayers.get(area);
        if (list == null) {
            return Collections.emptyList();
        }
        return new ArrayList<String>(list);
    }

    public void broadcastArea(int area, String message, String excludeAccount) {
        CopyOnWriteArrayList<String> list = areaPlayers.get(area);
        if (list == null) {
            return;
        }
        for (String account : list) {
            if (account.equals(excludeAccount)) {
                continue;
            }
            ClientHandler handler = online.get(account);
            if (handler != null) {
                handler.send(message);
            }
        }
    }

    public void broadcastAll(String message) {
        for (ClientHandler handler : online.values()) {
            handler.send(message);
        }
    }

    private CopyOnWriteArrayList<String> listOf(int area) {
        CopyOnWriteArrayList<String> list = areaPlayers.get(area);
        if (list == null) {
            list = new CopyOnWriteArrayList<String>();
            CopyOnWriteArrayList<String> existing = areaPlayers.putIfAbsent(area, list);
            if (existing != null) {
                list = existing;
            }
        }
        return list;
    }
}
