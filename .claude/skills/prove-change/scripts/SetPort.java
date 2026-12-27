import nintaco.preferences.AppPrefs;

public class SetPort {
    public static void main(String[] args) throws Exception {
        AppPrefs.load();
        AppPrefs prefs = AppPrefs.getInstance();
        prefs.getProgramServerPrefs().setPort(Integer.parseInt(args[0]));
        prefs.getUserInterfacePrefs().setAllowMultipleInstances(true);
        AppPrefs.save();
        Thread.sleep(500);
    }
}
