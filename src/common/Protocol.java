package common;

public final class Protocol {

    public static final String DELIM = "|";
    public static final String SPLIT = "\\|";

    // 客户端 -> 服务器
    public static final String REGISTER = "REGISTER";
    public static final String LOGIN = "LOGIN";
    public static final String MOVE = "MOVE";
    public static final String REFRESH = "REFRESH";
    public static final String EXPLORE = "EXPLORE";
    public static final String FIGHT = "FIGHT";
    public static final String CAPTURE = "CAPTURE";
    public static final String ITEM = "ITEM";
    public static final String CHALLENGE = "CHALLENGE";
    public static final String ACCEPT = "ACCEPT";
    public static final String DECLINE = "DECLINE";
    public static final String SKILL = "SKILL";
    public static final String ESCAPE = "ESCAPE";
    public static final String LOGOUT = "LOGOUT";

    // 服务器 -> 客户端
    public static final String OK = "OK";
    public static final String ERROR = "ERROR";
    public static final String AREA = "AREA";
    public static final String JOIN = "JOIN";
    public static final String LEAVE = "LEAVE";
    public static final String WILD = "WILD";
    public static final String CHALLENGE_REQUEST = "CHALLENGE_REQUEST";
    public static final String CHALLENGE_DECLINED = "CHALLENGE_DECLINED";
    public static final String BATTLE_START = "BATTLE_START";
    public static final String TURN_RESULT = "TURN_RESULT";
    public static final String CAPTURE_RESULT = "CAPTURE_RESULT";
    public static final String ITEM_RESULT = "ITEM_RESULT";
    public static final String STATUS = "STATUS";
    public static final String GOLD = "GOLD";
    public static final String SHOP_BUY = "SHOP_BUY";
    public static final String TEAM_GET = "TEAM_GET";
    public static final String TEAM_SET = "TEAM_SET";
    public static final String TEAM = "TEAM";
    public static final String NICKNAME = "NICKNAME";
    public static final String BATTLE_END = "BATTLE_END";
    public static final String BAG = "BAG";

    private Protocol() {
    }

    public static String join(String... parts) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) {
                builder.append(DELIM);
            }
            builder.append(parts[i]);
        }
        return builder.toString();
    }
}
