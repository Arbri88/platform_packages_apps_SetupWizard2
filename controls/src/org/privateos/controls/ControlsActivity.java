package org.privateos.controls;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Insets;
import android.location.LocationManager;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

/** Read-only status for the current profile. System Settings owns every edit. */
public final class ControlsActivity extends Activity {
    private TextView lock;
    private TextView location;
    private TextView vpn;
    private TextView dns;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.controls);
        requireViewById(R.id.page).setOnApplyWindowInsetsListener((page, insets) -> {
            Insets safe = insets.getInsets(WindowInsets.Type.systemBars()
                    | WindowInsets.Type.displayCutout());
            page.setPadding(safe.left, safe.top, safe.right, safe.bottom);
            return insets;
        });

        lock = row(R.id.device, R.drawable.ic_lock, R.string.security,
                Settings.ACTION_SECURITY_SETTINGS);
        location = row(R.id.device, R.drawable.ic_pin, R.string.location,
                Settings.ACTION_LOCATION_SOURCE_SETTINGS);
        row(R.id.apps, R.drawable.ic_bell, R.string.notification_access,
                Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                .setText(R.string.notification_hint);
        row(R.id.apps, R.drawable.ic_apps, R.string.manage_apps,
                Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS).setText(R.string.manage_apps_hint);
        vpn = row(R.id.network, R.drawable.ic_key, R.string.vpn, Settings.ACTION_VPN_SETTINGS);
        dns = row(R.id.network, R.drawable.ic_globe, R.string.network_settings,
                Settings.ACTION_WIRELESS_SETTINGS);
    }

    private TextView row(int groupId, int iconId, int titleId, String action) {
        ViewGroup group = requireViewById(groupId);
        View item = getLayoutInflater().inflate(R.layout.row, group, false);
        ImageView icon = item.requireViewById(R.id.icon);
        icon.setImageResource(iconId);
        TextView title = item.requireViewById(R.id.label);
        title.setText(titleId);
        item.setOnClickListener(view -> openSettings(action));
        group.addView(item);
        return item.requireViewById(R.id.detail);
    }

    private void openSettings(String action) {
        // Only follow our own fixed actions to an exported system activity.
        Intent intent = new Intent(action);
        ResolveInfo match = getPackageManager().resolveActivity(intent,
                PackageManager.MATCH_DEFAULT_ONLY | PackageManager.MATCH_SYSTEM_ONLY);
        if (match != null && match.activityInfo != null && match.activityInfo.exported
                && (match.activityInfo.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0) {
            try {
                intent.setClassName(match.activityInfo.packageName, match.activityInfo.name);
                startActivity(intent);
                return;
            } catch (ActivityNotFoundException | SecurityException ignored) {
                // Device policy or a vendor-specific activity may restrict access.
            }
        }
        Toast.makeText(this, R.string.unavailable, Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        KeyguardManager keyguard = getSystemService(KeyguardManager.class);
        lock.setText(keyguard == null ? R.string.unknown
                : keyguard.isDeviceSecure() ? R.string.lock_set : R.string.lock_absent);
        LocationManager services = getSystemService(LocationManager.class);
        location.setText(services == null ? R.string.unknown
                : services.isLocationEnabled() ? R.string.location_on : R.string.location_off);
        refreshConnection();
    }

    private void refreshConnection() {
        vpn.setText(R.string.unknown);
        dns.setText(R.string.unknown);
        ConnectivityManager manager = getSystemService(ConnectivityManager.class);
        if (manager == null) return;
        try {
            // Scope both readings to this app's default network in this profile.
            Network network = manager.getActiveNetwork();
            if (network == null) {
                vpn.setText(R.string.offline);
                dns.setText(R.string.offline);
                return;
            }
            NetworkCapabilities caps = manager.getNetworkCapabilities(network);
            if (caps != null) {
                vpn.setText(caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
                        ? R.string.vpn_on : R.string.vpn_off);
            }
            LinkProperties links = manager.getLinkProperties(network);
            if (links != null) {
                dns.setText(links.isPrivateDnsActive() ? R.string.dns_on : R.string.dns_off);
            }
        } catch (SecurityException ignored) {
            // A restricted profile may withhold network state. Leave it unknown.
        }
    }
}
