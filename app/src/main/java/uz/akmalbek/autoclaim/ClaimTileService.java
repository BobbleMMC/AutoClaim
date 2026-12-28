package uz.akmalbek.autoclaim;

import android.annotation.SuppressLint;
import android.app.PendingIntent;
import android.content.Intent;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

import java.util.List;

/** Quick Settings Tile to start/stop Auto Claim from the notification shade. */
public class ClaimTileService extends TileService {
    @Override
    public void onStartListening() {
        super.onStartListening();
        updateTile();
    }

    @Override
    public void onClick() {
        super.onClick();
        if (ClaimService.isRunning()) {
            ClaimService.instance.stop();
            updateTile();
            return;
        }
        Prefs prefs = new Prefs(this);
        List<String> games = prefs.activeGames();
        if (ClaimService.instance != null && !games.isEmpty()) {
            ClaimService.instance.start(games, false);
            updateTile();
            return;
        }
        openApp();
    }

    private void updateTile() {
        Tile tile = getQsTile();
        if (tile == null) return;
        if (ClaimService.isRunning()) {
            tile.setState(Tile.STATE_ACTIVE);
            tile.setSubtitle("Ishlamoqda");
        } else if (ClaimService.instance != null) {
            tile.setState(Tile.STATE_INACTIVE);
            tile.setSubtitle("Tayyor");
        } else {
            tile.setState(Tile.STATE_UNAVAILABLE);
            tile.setSubtitle("Ruxsat kerak");
        }
        tile.updateTile();
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    @SuppressWarnings("deprecation")
    private void openApp() {
        Intent intent = new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        if (Build.VERSION.SDK_INT >= 34) {
            PendingIntent pi = PendingIntent.getActivity(
                    this, 0, intent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            startActivityAndCollapse(pi);
        } else {
            startActivityAndCollapse(intent);
        }
    }
}
