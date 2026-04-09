package app.grapheneos.carrierconfig2.loader;

import android.os.PersistableBundle;
import android.service.carrier.CarrierIdentifier;
import android.telephony.CarrierConfigManager;
import android.util.Log;

import java.util.Set;

/**
 * Provides Visual Voicemail (VVM) carrier config overrides for carriers whose
 * CarrierSettings protobuf files are missing VVM configuration.
 *
 * The CarrierSettings protobuf database extracted from stock Pixel images does not
 * always include VVM config for every carrier. When KEY_VVM_TYPE_STRING is absent,
 * the AOSP Dialer cannot activate visual voicemail. This class provides the missing
 * VVM config values based on known carrier VVM infrastructure.
 *
 * Each override method is conservative: it only writes keys when KEY_VVM_TYPE_STRING
 * is not already set, so the .pb stays authoritative whenever upstream actually
 * populates the field.
 */
class VvmConfigOverrides {
    private static final String TAG = VvmConfigOverrides.class.getSimpleName();

    // T-Mobile US operates under 17 MCC/MNC pairs, all using CVVM.
    // Source: AOSP platform/packages/apps/Dialer res/xml/vvm_config.xml
    private static final Set<String> TMOBILE_US_MCCMNCS = Set.of(
            "310160", "310200", "310210", "310220", "310230", "310240", "310250",
            "310260", "310270", "310300", "310310", "310490", "310530", "310590",
            "310640", "310660", "310800"
    );

    /**
     * Apply VVM config overrides if the carrier's protobuf is missing VVM settings.
     * Only injects values when KEY_VVM_TYPE_STRING is not already set.
     *
     * Detection uses three independent signals that must ALL match for Visible
     * (MVNO disambiguation). T-Mobile US uses a flat MCC/MNC set since there is
     * no MVNO ambiguity.
     */
    static void apply(CarrierIdentifierExt carrierIdExt, String canonicalName, PersistableBundle bundle) {
        String existingVvmType = bundle.getString(CarrierConfigManager.KEY_VVM_TYPE_STRING);
        if (existingVvmType != null && !existingVvmType.isEmpty()) {
            return;
        }

        CarrierIdentifier cid = carrierIdExt.carrierIdentifier();
        String mcc = cid.getMcc();
        String mnc = cid.getMnc();
        String gid1 = cid.getGid1();

        // Visible (Verizon MVNO): MCC 311, MNC 480, GID1 starts with BAE2
        if ("311".equals(mcc) && "480".equals(mnc)
                && gid1 != null && gid1.toUpperCase().startsWith("BAE2")
                && "visiblev_us".equals(canonicalName)) {
            applyVisible(bundle);
            return;
        }

        // T-Mobile US: 17 MCC/MNC pairs, all CVVM
        if (TMOBILE_US_MCCMNCS.contains(mcc + mnc)) {
            applyTmobileUs(bundle);
        }
    }

    /**
     * Verizon VVM3 config, used by Verizon and its MVNOs (e.g. Visible).
     * Source: AOSP platform/packages/apps/Dialer vvm_config.xml
     */
    private static void applyVisible(PersistableBundle bundle) {
        bundle.putString(CarrierConfigManager.KEY_VVM_TYPE_STRING, "vvm_type_vvm3");
        bundle.putString(CarrierConfigManager.KEY_VVM_DESTINATION_NUMBER_STRING, "900080006200");
        bundle.putInt(CarrierConfigManager.KEY_VVM_PORT_NUMBER_INT, 0);
        bundle.putString(CarrierConfigManager.KEY_VVM_CLIENT_PREFIX_STRING, "//VZWVVM");
        bundle.putBoolean(CarrierConfigManager.KEY_VVM_PREFETCH_BOOL, true);
        bundle.putBoolean(CarrierConfigManager.KEY_VVM_CELLULAR_DATA_REQUIRED_BOOL, true);
        bundle.putBoolean(CarrierConfigManager.KEY_VVM_LEGACY_MODE_ENABLED_BOOL, true);
        Log.d(TAG, "applied Visible VVM3 overrides");
    }

    /**
     * T-Mobile US CVVM config.
     * Source: AOSP platform/packages/apps/Dialer vvm_config.xml (oreo-dev)
     */
    private static void applyTmobileUs(PersistableBundle bundle) {
        bundle.putString(CarrierConfigManager.KEY_VVM_TYPE_STRING, "vvm_type_cvvm");
        bundle.putString(CarrierConfigManager.KEY_VVM_DESTINATION_NUMBER_STRING, "122");
        bundle.putInt(CarrierConfigManager.KEY_VVM_PORT_NUMBER_INT, 1808);
        bundle.putStringArray(CarrierConfigManager.KEY_VVM_DISABLED_CAPABILITIES_STRING_ARRAY,
                new String[]{"AUTH=DIGEST-MD5"});
        bundle.putStringArray(CarrierConfigManager.KEY_CARRIER_VVM_PACKAGE_NAME_STRING_ARRAY,
                new String[]{"com.google.android.dialer"});
        Log.d(TAG, "applied T-Mobile US CVVM overrides");
    }
}
