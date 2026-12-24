#!/system/bin/sh
# Universal Android handheld storage probe v4.0. Read-only diagnostics.
# Writes only the text report in Download. No serial numbers or CID collected.
OUT=/sdcard/Download/flash_probe_report.txt

field() {
    value=$(cat "$2" 2>&1)
    rc=$?
    if [ "$rc" -eq 0 ]; then
        printf '%s = %s\n' "$1" "$value"
    else
        printf '%s = [UNAVAILABLE] %s\n' "$1" "$value"
    fi
}
prop() { printf '%s = %s\n' "$1" "$(getprop "$1")"; }
life() {
    case "$1" in
        0x01|0x1|01) echo '0-10% estimated life used';;
        0x02|0x2|02) echo '10-20% estimated life used';;
        0x03|0x3|03) echo '20-30% estimated life used';;
        0x04|0x4|04) echo '30-40% estimated life used';;
        0x05|0x5|05) echo '40-50% estimated life used';;
        0x06|0x6|06) echo '50-60% estimated life used';;
        0x07|0x7|07) echo '60-70% estimated life used';;
        0x08|0x8|08) echo '70-80% estimated life used';;
        0x09|0x9|09) echo '80-90% estimated life used';;
        0x0[aA]|0x[aA]|0[aA]) echo '90-100% estimated life used';;
        0x0[bB]|0x[bB]|0[bB]) echo 'Exceeded estimated life';;
        *) echo 'Unknown / unavailable / reserved';;
    esac
}
eol() {
    case "$1" in
        0x01|0x1|01) echo 'Normal';;
        0x02|0x2|02) echo 'Warning';;
        0x03|0x3|03) echo 'Urgent';;
        *) echo 'Unknown / unavailable / reserved';;
    esac
}
ufs_seen='|'
ufs_count=0
probe_ufs() {
    p=$1
    [ -n "$p" ] || return
    [ -d "$p" ] || return
    canonical=$(readlink -f "$p" 2>/dev/null)
    [ -n "$canonical" ] && p=$canonical
    # Recognize a descriptor directory, or a UFS-named controller even when
    # directory listing is blocked. Do not require readable leaf metadata.
    case "${p##*/}" in
        *ufs*|*UFS*) ;;
        *) [ -d "$p/device_descriptor" ] || [ -d "$p/health_descriptor" ] || return;;
    esac
    case "$ufs_seen" in *"|$p|"*) return;; esac
    ufs_seen="${ufs_seen}${p}|"
    ufs_count=$((ufs_count+1))
    printf '\n===== UFS CONTROLLER %s =====\npath = %s\n' "$ufs_count" "$p"
    printf 'driver = %s\n' "$(readlink "$p/driver" 2>/dev/null)"
    # Explicit filenames: listing/globbing descriptor directories may fail
    # even if individual attributes are readable (observed on RG DDS).
    for n in eol_info life_time_estimation_a life_time_estimation_b; do
        field "$n" "$p/health_descriptor/$n"
    done
    e=$(cat "$p/health_descriptor/eol_info" 2>/dev/null)
    a=$(cat "$p/health_descriptor/life_time_estimation_a" 2>/dev/null)
    b=$(cat "$p/health_descriptor/life_time_estimation_b" 2>/dev/null)
    printf 'Pre-EOL decoded = %s\nLife A decoded = %s\nLife B decoded = %s\n' "$(eol "$e")" "$(life "$a")" "$(life "$b")"
    for n in manufacturer_name product_name product_revision; do
        field "$n" "$p/string_descriptors/$n"
    done
    for n in specification_version manufacturer_id manufacturing_date device_version number_of_luns queue_depth ufs_features ext_feature_sup hpb_version wb_type wb_shared_alloc_units; do
        field "$n" "$p/device_descriptor/$n"
    done
    for n in raw_device_capacity allocation_unit_size min_addressable_block_size optimal_read_block_size optimal_write_block_size; do
        field "$n" "$p/geometry_descriptor/$n"
    done
    for n in unipro_version mphy_version; do field "$n" "$p/interconnect_descriptor/$n"; done
    for n in gear lane mode rate dev_pm link_state; do field "link_$n" "$p/power_info/$n"; done
}

main() {
    echo '===== UNIVERSAL ANDROID FLASH PROBE v4.0 ====='
    date
    id
    getenforce 2>&1
    uname -r
    printf '\n%s\n' '===== DEVICE / FIRMWARE ====='
    for n in ro.product.manufacturer ro.product.brand ro.product.model ro.product.device ro.soc.manufacturer ro.soc.model ro.board.platform ro.build.version.release ro.build.version.sdk ro.build.display.id ro.build.version.security_patch ro.boot.bootdevice ro.boot.boot_devices; do prop "$n"; done
    printf '\n%s\n' '===== MEMORY ====='
    grep -E '^(MemTotal|MemAvailable|SwapTotal):' /proc/meminfo
    for n in ro.boot.ddr_type ro.boot.ddr_size ro.boot.ddrinfo ro.boot.ddr_info; do prop "$n"; done
    # Vendor-specific hints only; numeric DDR type values are not universal.
    for p in /sys/devices/soc0/ddr_type /sys/devices/soc0/ddr_manufacturer /sys/class/socinfo/ddr_type; do
        field "$p" "$p"
    done
    printf '\n%s\n' '===== UFS DISCOVERY ====='
    # 1. Explicit boot controller paths (works without listing sysfs).
    boot=$(printf '%s\n%s\n' "$(getprop ro.boot.bootdevice)" "$(getprop ro.boot.boot_devices)" | tr ',' ' ')
    for token in $boot; do
        case "$token" in *ufs*|*UFS*) ;; *) continue;; esac
        case "$token" in /sys/*) probe_ufs "$token";; esac
        leaf=${token##*/}
        probe_ufs "/sys/devices/platform/soc/$leaf"
        probe_ufs "/sys/bus/platform/devices/$leaf"
        probe_ufs "/sys/devices/platform/$token"
        probe_ufs "/sys/devices/platform/$leaf"
    done
    # 2. Derive controllers from SCSI host/block topology.
    for link in /sys/class/scsi_host/host* /sys/class/scsi_host/host0 /sys/class/scsi_host/host1 /sys/class/block/sd[a-z] /sys/class/block/sda /sys/class/block/sdb; do
        path=$(readlink -f "$link" 2>/dev/null)
        case "$path" in /sys/devices/*) ;; *) continue;; esac
        while [ "$path" != /sys/devices ] && [ "$path" != / ] && [ -n "$path" ]; do
            case "${path##*/}" in *ufs*|*UFS*) probe_ufs "$path";; esac
            path=${path%/*}
        done
    done
    # 3. Common platform names and driver symlinks; only discovery uses globs.
    for p in /sys/bus/platform/devices/*ufs* /sys/devices/platform/soc/*ufs* /sys/devices/platform/*ufs* /sys/bus/platform/drivers/*ufs*/*; do
        case "$p" in *\**) continue;; esac
        case "$p" in */drivers/*)
            # Driver entries must be device symlinks, not bind/unbind/module.
            [ -L "$p" ] || continue;; esac
        probe_ufs "$p"
    done
    echo "UFS controllers reported = $ufs_count"
    printf '\n%s\n' '===== SCSI BLOCK DEVICES (may include USB; each UFS LUN is not a separate chip) ====='
    for n in a b c d e f g h i j k l m n o p; do
        p=/sys/class/block/sd$n
        [ -d "$p" ] || continue
        echo "--- sd$n ---"
        echo "path = $(readlink -f "$p" 2>/dev/null)"
        for f in vendor model rev; do field "$f" "$p/device/$f"; done
        field 'size_512byte_sectors' "$p/size"
        field removable "$p/removable"
    done
    printf '\n%s\n' '===== MMC / SD BLOCK DEVICES ====='
    mmc_count=0
    for n in 0 1 2 3 4 5 6 7 8 9; do
        p=/sys/class/block/mmcblk$n
        [ -d "$p" ] || continue
        mmc_count=$((mmc_count+1))
        echo "--- mmcblk$n ---"
        echo "path = $(readlink -f "$p" 2>/dev/null)"
        field 'size_512byte_sectors' "$p/size"
        field removable "$p/removable"
        t=$(cat "$p/device/type" 2>/dev/null)
        field card_type "$p/device/type"
        # Boot partitions distinguish embedded MMC from an external SD card.
        embedded=0
        if [ -L "${p}boot0" ] && [ -L "${p}boot1" ]; then
            embedded=1
            echo "mmc_boot_partitions = 1"
        fi
        case "$t" in
            SD|SDIO|SDcombo) echo 'External SD/SDIO: skipping eMMC health interpretation'; continue;;
            MMC) echo 'MMC device (typically embedded eMMC)';;
            *) echo 'MMC type unavailable; health fields are candidates only';;
        esac
        for f in name manfid oemid date rev fwrev hwrev prv pre_eol_info life_time; do field "$f" "$p/device/$f"; done
        e=$(cat "$p/device/pre_eol_info" 2>/dev/null)
        v=$(cat "$p/device/life_time" 2>/dev/null)
        # Only use vendor boot data for the MMC device that hosts userdata.
        case "$(readlink -f /dev/block/by-name/userdata 2>/dev/null)" in
            /dev/block/mmcblk${n}p[0-9]*)
                if [ "$embedded" = 1 ] || [ "$t" = MMC ]; then
                    echo "userdata_mmc = 1"
                    if [ -d /proc/bootdevice ]; then
                        for key in life_time_est_typ_a life_time_est_typ_b pre_eol_info product_name manfid; do
                            field "boot_$key" "/proc/bootdevice/$key"
                        done
                    fi
                fi;;
        esac
        if [ "$t" = MMC ] && [ -n "$v" ]; then
            a=${v%% *}; b=${v##* }
            printf 'Pre-EOL decoded = %s\nLife A decoded = %s\nLife B decoded = %s\n' "$(eol "$e")" "$(life "$a")" "$(life "$b")"
        fi
    done
    echo "MMC/SD block devices reported = $mmc_count"
    printf '\n%s\n' '===== NOTES ====='
    echo 'UNAVAILABLE means missing or access denied; not zero or healthy.'
    echo 'Life values are estimated wear bins, not precise remaining time or proof of recycling.'
    echo 'No lifetime total writes are inferred. No serial/CID intentionally collected.'
    echo '===== END ====='
}

# Report only; no changes to hardware, system settings or security policy.
if [ "$1" = "--stdout" ]; then
    main
else
    main > "$OUT" 2>&1
fi
