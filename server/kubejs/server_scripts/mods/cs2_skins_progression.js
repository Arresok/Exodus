// -----------------------------------------
// Exodus CS2 Skins Progression System + Interactive Stats & Collection GUI
// Combo: Gun-Kill Unlocks (90 rare/epic skins) + Animated CS2 Case (89 Covert skins)
// Menu: /cs2, /cs2stats, or FTB Library inventory sidebar button
// -----------------------------------------

const $CS2EventPriority = Java.loadClass('net.neoforged.bus.api.EventPriority');
const $CS2EntityKillByGunEvent = Java.loadClass('com.tacz.guns.api.event.common.EntityKillByGunEvent');
const $CS2SkinAttachment = Java.loadClass('org.minechestplate.mcpskins.skin.SkinAttachment');
const $CS2UnlockSource = Java.loadClass('org.minechestplate.mcpskins.api.UnlockSource');
const $CS2Enemy = Java.loadClass('net.minecraft.world.entity.monster.Enemy');
const $CS2CompoundTag = Java.loadClass('net.minecraft.nbt.CompoundTag');
const $CS2CustomData = Java.loadClass('net.minecraft.world.item.component.CustomData');
const $CS2DataComponents = Java.loadClass('net.minecraft.core.component.DataComponents');

const CS2_KILL_SKINS = {
    "suffuse:aks74u": [
        {
            "id": "cs2_sf_aks74u_blaze",
            "name": "AKS-74U | Blaze",
            "rarity": "rare",
            "kills": 50
        },
        {
            "id": "cs2_sf_aks74u_vulcan",
            "name": "AKS-74U | Vulcan",
            "rarity": "epic",
            "kills": 100
        }
    ],
    "suffuse:an94": [
        {
            "id": "cs2_sf_an94_sapphire",
            "name": "AN-94 | Doppler Sapphire",
            "rarity": "epic",
            "kills": 50
        }
    ],
    "suffuse:ar57": [
        {
            "id": "cs2_sf_ar57_blaze",
            "name": "AR-57 | Blaze",
            "rarity": "rare",
            "kills": 50
        }
    ],
    "suffuse:aw50": [
        {
            "id": "cs2_sf_aw50_blaze",
            "name": "AW50 | Blaze",
            "rarity": "rare",
            "kills": 50
        }
    ],
    "suffuse:axmc": [
        {
            "id": "cs2_sf_axmc_sapphire",
            "name": "AXMC | Doppler Sapphire",
            "rarity": "epic",
            "kills": 50
        }
    ],
    "suffuse:axsr": [
        {
            "id": "cs2_sf_axsr_blaze",
            "name": "AXSR | Blaze",
            "rarity": "rare",
            "kills": 50
        }
    ],
    "suffuse:dvl10": [
        {
            "id": "cs2_sf_dvl10_blaze",
            "name": "DVL-10 | Blaze",
            "rarity": "rare",
            "kills": 50
        },
        {
            "id": "cs2_sf_dvl10_sapphire",
            "name": "DVL-10 | Doppler Sapphire",
            "rarity": "epic",
            "kills": 100
        }
    ],
    "suffuse:famas": [
        {
            "id": "cs2_sf_famas_vulcan",
            "name": "FAMAS | Vulcan",
            "rarity": "epic",
            "kills": 50
        }
    ],
    "suffuse:gen12": [
        {
            "id": "cs2_sf_gen12_blue_gem",
            "name": "GEN-12 | Case Hardened",
            "rarity": "epic",
            "kills": 50
        },
        {
            "id": "cs2_sf_gen12_sapphire",
            "name": "GEN-12 | Doppler Sapphire",
            "rarity": "epic",
            "kills": 100
        }
    ],
    "suffuse:gepardpdw": [
        {
            "id": "cs2_sf_gepardpdw_sapphire",
            "name": "Gepard PDW | Doppler Sapphire",
            "rarity": "epic",
            "kills": 50
        }
    ],
    "suffuse:gm6": [
        {
            "id": "cs2_sf_gm6_blaze",
            "name": "GM6 Lynx | Blaze",
            "rarity": "rare",
            "kills": 50
        }
    ],
    "suffuse:ks23m": [
        {
            "id": "cs2_sf_ks23m_blaze",
            "name": "KS-23M | Blaze",
            "rarity": "rare",
            "kills": 50
        }
    ],
    "suffuse:l115a3": [
        {
            "id": "cs2_sf_l115a3_sapphire",
            "name": "L115A3 | Doppler Sapphire",
            "rarity": "epic",
            "kills": 50
        }
    ],
    "suffuse:l119a2": [
        {
            "id": "cs2_sf_l119a2_blaze",
            "name": "L119A2 | Blaze",
            "rarity": "rare",
            "kills": 50
        }
    ],
    "suffuse:m200": [
        {
            "id": "cs2_sf_m200_sapphire",
            "name": "M200 Intervention | Doppler Sapphire",
            "rarity": "epic",
            "kills": 50
        }
    ],
    "suffuse:mg338": [
        {
            "id": "cs2_sf_mg338_vulcan",
            "name": "MG 338 | Vulcan",
            "rarity": "epic",
            "kills": 50
        }
    ],
    "suffuse:mk47": [
        {
            "id": "cs2_sf_mk47_vulcan",
            "name": "Mk47 Mutant | Vulcan",
            "rarity": "epic",
            "kills": 50
        }
    ],
    "suffuse:mpdr": [
        {
            "id": "cs2_sf_mpdr_sapphire",
            "name": "MPDR | Doppler Sapphire",
            "rarity": "epic",
            "kills": 50
        }
    ],
    "suffuse:n4": [
        {
            "id": "cs2_sf_n4_blaze",
            "name": "Noveske N4 | Blaze",
            "rarity": "rare",
            "kills": 50
        }
    ],
    "suffuse:pp19": [
        {
            "id": "cs2_sf_pp19_blaze",
            "name": "PP-19 Bizon | Blaze",
            "rarity": "rare",
            "kills": 50
        }
    ],
    "suffuse:python": [
        {
            "id": "cs2_sf_python_sapphire",
            "name": "Colt Python | Doppler Sapphire",
            "rarity": "epic",
            "kills": 50
        }
    ],
    "suffuse:qbz191": [
        {
            "id": "cs2_sf_qbz191_blaze",
            "name": "QBZ-191 | Blaze",
            "rarity": "rare",
            "kills": 50
        }
    ],
    "suffuse:qbz192": [
        {
            "id": "cs2_sf_qbz192_blaze",
            "name": "QBZ-192 | Blaze",
            "rarity": "rare",
            "kills": 50
        },
        {
            "id": "cs2_sf_qbz192_sapphire",
            "name": "QBZ-192 | Doppler Sapphire",
            "rarity": "epic",
            "kills": 100
        }
    ],
    "suffuse:qbz951": [
        {
            "id": "cs2_sf_qbz951_vulcan",
            "name": "QBZ-95-1 | Vulcan",
            "rarity": "epic",
            "kills": 50
        }
    ],
    "suffuse:qsz92g": [
        {
            "id": "cs2_sf_qsz92g_blue_gem",
            "name": "QSZ-92G | Case Hardened",
            "rarity": "epic",
            "kills": 50
        },
        {
            "id": "cs2_sf_qsz92g_sapphire",
            "name": "QSZ-92G | Doppler Sapphire",
            "rarity": "epic",
            "kills": 100
        }
    ],
    "suffuse:rm277": [
        {
            "id": "cs2_sf_rm277_sapphire",
            "name": "RM277 | Doppler Sapphire",
            "rarity": "epic",
            "kills": 50
        }
    ],
    "suffuse:spas12": [
        {
            "id": "cs2_sf_spas12_blaze",
            "name": "SPAS-12 | Blaze",
            "rarity": "rare",
            "kills": 50
        }
    ],
    "suffuse:svd": [
        {
            "id": "cs2_sf_svd_blue_gem",
            "name": "SVD Dragunov | Case Hardened",
            "rarity": "epic",
            "kills": 50
        }
    ],
    "suffuse:sw_686": [
        {
            "id": "cs2_sf_sw_686_blaze",
            "name": "S&W 686 | Blaze",
            "rarity": "rare",
            "kills": 50
        }
    ],
    "suffuse:tec9": [
        {
            "id": "cs2_sf_tec9_sapphire",
            "name": "TEC-9 | Doppler Sapphire",
            "rarity": "epic",
            "kills": 50
        }
    ],
    "suffuse:tt33": [
        {
            "id": "cs2_sf_tt33_blaze",
            "name": "TT-33 | Blaze",
            "rarity": "rare",
            "kills": 50
        }
    ],
    "suffuse:tti2011": [
        {
            "id": "cs2_sf_tti2011_blaze",
            "name": "TTI 2011 | Blaze",
            "rarity": "rare",
            "kills": 50
        }
    ],
    "suffuse:ump45": [
        {
            "id": "cs2_sf_ump45_vulcan",
            "name": "UMP-45 | Vulcan",
            "rarity": "epic",
            "kills": 50
        }
    ],
    "suffuse:usp45": [
        {
            "id": "cs2_sf_usp45_sapphire",
            "name": "USP-45 | Doppler Sapphire",
            "rarity": "epic",
            "kills": 50
        }
    ],
    "suffuse:viper2011": [
        {
            "id": "cs2_sf_viper2011_sapphire",
            "name": "Viper 2011 | Doppler Sapphire",
            "rarity": "epic",
            "kills": 50
        }
    ],
    "suffuse:xm7": [
        {
            "id": "cs2_sf_xm7_blaze",
            "name": "XM7 | Blaze",
            "rarity": "rare",
            "kills": 50
        }
    ],
    "tacz:aa12": [
        {
            "id": "cs2_aa12_vulcan",
            "name": "AA-12 | Vulcan",
            "rarity": "epic",
            "kills": 50
        }
    ],
    "tacz:ai_awp": [
        {
            "id": "cs2_ai_awp_sapphire",
            "name": "AWP | Doppler Sapphire",
            "rarity": "epic",
            "kills": 50
        }
    ],
    "tacz:ak47": [
        {
            "id": "cs2_ak47_blue_gem",
            "name": "AK-47 | Case Hardened",
            "rarity": "epic",
            "kills": 50
        }
    ],
    "tacz:aug": [
        {
            "id": "cs2_aug_blaze",
            "name": "AUG A3 | Blaze",
            "rarity": "rare",
            "kills": 50
        }
    ],
    "tacz:b93r": [
        {
            "id": "cs2_b93r_blaze",
            "name": "Beretta 93R | Blaze",
            "rarity": "rare",
            "kills": 50
        },
        {
            "id": "cs2_b93r_sapphire",
            "name": "Beretta 93R | Doppler Sapphire",
            "rarity": "epic",
            "kills": 100
        }
    ],
    "tacz:cz75": [
        {
            "id": "cs2_cz75_sapphire",
            "name": "CZ-75 | Doppler Sapphire",
            "rarity": "epic",
            "kills": 50
        }
    ],
    "tacz:deagle": [
        {
            "id": "cs2_deagle_blaze",
            "name": "Desert Eagle | Blaze",
            "rarity": "rare",
            "kills": 50
        },
        {
            "id": "cs2_deagle_blue_gem",
            "name": "Desert Eagle | Case Hardened",
            "rarity": "epic",
            "kills": 100
        }
    ],
    "tacz:fn_evolys": [
        {
            "id": "cs2_fn_evolys_sapphire",
            "name": "FN Evolys | Doppler Sapphire",
            "rarity": "epic",
            "kills": 50
        }
    ],
    "tacz:fn_fal": [
        {
            "id": "cs2_fn_fal_vulcan",
            "name": "FN FAL | Vulcan",
            "rarity": "epic",
            "kills": 50
        }
    ],
    "tacz:g36k": [
        {
            "id": "cs2_g36k_blaze",
            "name": "G36K | Blaze",
            "rarity": "rare",
            "kills": 50
        },
        {
            "id": "cs2_g36k_sapphire",
            "name": "G36K | Doppler Sapphire",
            "rarity": "epic",
            "kills": 100
        }
    ],
    "tacz:glock_17": [
        {
            "id": "cs2_glock_17_sapphire",
            "name": "Glock-17 | Doppler Sapphire",
            "rarity": "epic",
            "kills": 50
        }
    ],
    "tacz:hk416d": [
        {
            "id": "cs2_hk416d_vulcan",
            "name": "HK416D | Vulcan",
            "rarity": "epic",
            "kills": 50
        }
    ],
    "tacz:hk_g3": [
        {
            "id": "cs2_hk_g3_blue_gem",
            "name": "HK G3 | Case Hardened",
            "rarity": "epic",
            "kills": 50
        },
        {
            "id": "cs2_hk_g3_sapphire",
            "name": "HK G3 | Doppler Sapphire",
            "rarity": "epic",
            "kills": 100
        }
    ],
    "tacz:hk_mk23": [
        {
            "id": "cs2_hk_mk23_blaze",
            "name": "HK MK23 | Blaze",
            "rarity": "rare",
            "kills": 50
        }
    ],
    "tacz:hk_mp5a5": [
        {
            "id": "cs2_hk_mp5a5_sapphire",
            "name": "MP5A5 | Doppler Sapphire",
            "rarity": "epic",
            "kills": 50
        },
        {
            "id": "cs2_hk_mp5a5_vulcan",
            "name": "MP5A5 | Vulcan",
            "rarity": "epic",
            "kills": 100
        }
    ],
    "tacz:kar98": [
        {
            "id": "cs2_kar98_sapphire",
            "name": "Kar98k | Doppler Sapphire",
            "rarity": "epic",
            "kills": 50
        }
    ],
    "tacz:m1014": [
        {
            "id": "cs2_m1014_sapphire",
            "name": "M1014 | Doppler Sapphire",
            "rarity": "epic",
            "kills": 50
        }
    ],
    "tacz:m107": [
        {
            "id": "cs2_m107_blaze",
            "name": "M107 | Blaze",
            "rarity": "rare",
            "kills": 50
        }
    ],
    "tacz:m16a1": [
        {
            "id": "cs2_m16a1_blaze",
            "name": "M16A1 | Blaze",
            "rarity": "rare",
            "kills": 50
        }
    ],
    "tacz:m16a4": [
        {
            "id": "cs2_m16a4_sapphire",
            "name": "M16A4 | Doppler Sapphire",
            "rarity": "epic",
            "kills": 50
        }
    ],
    "tacz:m1911": [
        {
            "id": "cs2_m1911_blaze",
            "name": "M1911 | Blaze",
            "rarity": "rare",
            "kills": 50
        }
    ],
    "tacz:m700": [
        {
            "id": "cs2_m700_blue_gem",
            "name": "M700 | Case Hardened",
            "rarity": "epic",
            "kills": 50
        },
        {
            "id": "cs2_m700_sapphire",
            "name": "M700 | Doppler Sapphire",
            "rarity": "epic",
            "kills": 100
        }
    ],
    "tacz:m870": [
        {
            "id": "cs2_m870_blue_gem",
            "name": "M870 | Case Hardened",
            "rarity": "epic",
            "kills": 50
        },
        {
            "id": "cs2_m870_sapphire",
            "name": "M870 | Doppler Sapphire",
            "rarity": "epic",
            "kills": 100
        }
    ],
    "tacz:mk14": [
        {
            "id": "cs2_mk14_blaze",
            "name": "Mk14 EBR | Blaze",
            "rarity": "rare",
            "kills": 50
        },
        {
            "id": "cs2_mk14_sapphire",
            "name": "Mk14 EBR | Doppler Sapphire",
            "rarity": "epic",
            "kills": 100
        }
    ],
    "tacz:p320": [
        {
            "id": "cs2_p320_blaze",
            "name": "P320 | Blaze",
            "rarity": "rare",
            "kills": 50
        }
    ],
    "tacz:p90": [
        {
            "id": "cs2_p90_blaze",
            "name": "P90 | Blaze",
            "rarity": "rare",
            "kills": 50
        }
    ],
    "tacz:qbz_191": [
        {
            "id": "cs2_qbz_191_blaze",
            "name": "QBZ-191 | Blaze",
            "rarity": "rare",
            "kills": 50
        }
    ],
    "tacz:rhino357": [
        {
            "id": "cs2_rhino357_blaze",
            "name": "Rhino .357 | Blaze",
            "rarity": "rare",
            "kills": 50
        },
        {
            "id": "cs2_rhino357_sapphire",
            "name": "Rhino .357 | Doppler Sapphire",
            "rarity": "epic",
            "kills": 100
        }
    ],
    "tacz:rpk": [
        {
            "id": "cs2_rpk_blaze",
            "name": "RPK | Blaze",
            "rarity": "rare",
            "kills": 50
        }
    ],
    "tacz:scar_h": [
        {
            "id": "cs2_scar_h_blaze",
            "name": "SCAR-H | Blaze",
            "rarity": "rare",
            "kills": 50
        }
    ],
    "tacz:scar_l": [
        {
            "id": "cs2_scar_l_sapphire",
            "name": "SCAR-L | Doppler Sapphire",
            "rarity": "epic",
            "kills": 50
        }
    ],
    "tacz:sks_tactical": [
        {
            "id": "cs2_sks_tactical_blaze",
            "name": "SKS Tactical | Blaze",
            "rarity": "rare",
            "kills": 50
        }
    ],
    "tacz:spas_12": [
        {
            "id": "cs2_spas_12_blaze",
            "name": "SPAS-12 | Blaze",
            "rarity": "rare",
            "kills": 50
        }
    ],
    "tacz:spr15hb": [
        {
            "id": "cs2_spr15hb_blaze",
            "name": "SPR-15 HB | Blaze",
            "rarity": "rare",
            "kills": 50
        }
    ],
    "tacz:taurus500": [
        {
            "id": "cs2_taurus500_vulcan",
            "name": "Taurus .500 | Vulcan",
            "rarity": "epic",
            "kills": 50
        }
    ],
    "tacz:type_81": [
        {
            "id": "cs2_type_81_sapphire",
            "name": "Type 81 | Doppler Sapphire",
            "rarity": "epic",
            "kills": 50
        }
    ],
    "tacz:ump45": [
        {
            "id": "cs2_ump45_sapphire",
            "name": "UMP-45 | Doppler Sapphire",
            "rarity": "epic",
            "kills": 50
        }
    ],
    "tacz:uzi": [
        {
            "id": "cs2_uzi_vulcan",
            "name": "UZI | Vulcan",
            "rarity": "epic",
            "kills": 50
        }
    ],
    "tacz:vector45": [
        {
            "id": "cs2_vector45_blaze",
            "name": "Vector .45 | Blaze",
            "rarity": "rare",
            "kills": 50
        },
        {
            "id": "cs2_vector45_sapphire",
            "name": "Vector .45 | Doppler Sapphire",
            "rarity": "epic",
            "kills": 100
        }
    ]
};

const CS2_CASE_SKINS = [
    {
        "id": "cs2_aa12_printstream",
        "gun": "tacz:aa12",
        "name": "AA-12 | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_ai_awp_asiimov",
        "gun": "tacz:ai_awp",
        "name": "AWP | Asiimov",
        "rarity": "legendary"
    },
    {
        "id": "cs2_ai_awp_fade",
        "gun": "tacz:ai_awp",
        "name": "AWP | Fade",
        "rarity": "legendary"
    },
    {
        "id": "cs2_ak47_asiimov",
        "gun": "tacz:ak47",
        "name": "AK-47 | Asiimov",
        "rarity": "legendary"
    },
    {
        "id": "cs2_ak47_printstream",
        "gun": "tacz:ak47",
        "name": "AK-47 | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_aug_asiimov",
        "gun": "tacz:aug",
        "name": "AUG A3 | Asiimov",
        "rarity": "legendary"
    },
    {
        "id": "cs2_cz75_neon_rider",
        "gun": "tacz:cz75",
        "name": "CZ-75 | Neon Rider",
        "rarity": "legendary"
    },
    {
        "id": "cs2_deagle_printstream",
        "gun": "tacz:deagle",
        "name": "Desert Eagle | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_fn_evolys_neon_rider",
        "gun": "tacz:fn_evolys",
        "name": "FN Evolys | Neon Rider",
        "rarity": "legendary"
    },
    {
        "id": "cs2_fn_fal_printstream",
        "gun": "tacz:fn_fal",
        "name": "FN FAL | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_glock_17_printstream",
        "gun": "tacz:glock_17",
        "name": "Glock-17 | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_hk416d_emerald",
        "gun": "tacz:hk416d",
        "name": "HK416D | Gamma Emerald",
        "rarity": "legendary"
    },
    {
        "id": "cs2_hk416d_printstream",
        "gun": "tacz:hk416d",
        "name": "HK416D | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_hk_mk23_asiimov",
        "gun": "tacz:hk_mk23",
        "name": "HK MK23 | Asiimov",
        "rarity": "legendary"
    },
    {
        "id": "cs2_hk_mp5a5_neon_rider",
        "gun": "tacz:hk_mp5a5",
        "name": "MP5A5 | Neon Rider",
        "rarity": "legendary"
    },
    {
        "id": "cs2_kar98_printstream",
        "gun": "tacz:kar98",
        "name": "Kar98k | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_m1014_printstream",
        "gun": "tacz:m1014",
        "name": "M1014 | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_m107_fade",
        "gun": "tacz:m107",
        "name": "M107 | Fade",
        "rarity": "legendary"
    },
    {
        "id": "cs2_m16a1_fade",
        "gun": "tacz:m16a1",
        "name": "M16A1 | Fade",
        "rarity": "legendary"
    },
    {
        "id": "cs2_m16a4_printstream",
        "gun": "tacz:m16a4",
        "name": "M16A4 | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_m1911_fade",
        "gun": "tacz:m1911",
        "name": "M1911 | Fade",
        "rarity": "legendary"
    },
    {
        "id": "cs2_m249_emerald",
        "gun": "tacz:m249",
        "name": "M249 | Gamma Emerald",
        "rarity": "legendary"
    },
    {
        "id": "cs2_m249_printstream",
        "gun": "tacz:m249",
        "name": "M249 | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_m4a1_fade",
        "gun": "tacz:m4a1",
        "name": "M4A1 | Fade",
        "rarity": "legendary"
    },
    {
        "id": "cs2_m4a1_neon_rider",
        "gun": "tacz:m4a1",
        "name": "M4A1 | Neon Rider",
        "rarity": "legendary"
    },
    {
        "id": "cs2_m4a1_printstream",
        "gun": "tacz:m4a1",
        "name": "M4A1 | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_m95_emerald",
        "gun": "tacz:m95",
        "name": "M95 | Gamma Emerald",
        "rarity": "legendary"
    },
    {
        "id": "cs2_m95_printstream",
        "gun": "tacz:m95",
        "name": "M95 | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_m9a4_emerald",
        "gun": "tacz:m9a4",
        "name": "M9A4 | Gamma Emerald",
        "rarity": "legendary"
    },
    {
        "id": "cs2_m9a4_printstream",
        "gun": "tacz:m9a4",
        "name": "M9A4 | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_p320_printstream",
        "gun": "tacz:p320",
        "name": "P320 | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_p90_asiimov",
        "gun": "tacz:p90",
        "name": "P90 | Asiimov",
        "rarity": "legendary"
    },
    {
        "id": "cs2_qbz_191_printstream",
        "gun": "tacz:qbz_191",
        "name": "QBZ-191 | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_qbz_95_emerald",
        "gun": "tacz:qbz_95",
        "name": "QBZ-95 | Gamma Emerald",
        "rarity": "legendary"
    },
    {
        "id": "cs2_qbz_95_printstream",
        "gun": "tacz:qbz_95",
        "name": "QBZ-95 | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_rpk_printstream",
        "gun": "tacz:rpk",
        "name": "RPK | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_scar_h_asiimov",
        "gun": "tacz:scar_h",
        "name": "SCAR-H | Asiimov",
        "rarity": "legendary"
    },
    {
        "id": "cs2_scar_h_emerald",
        "gun": "tacz:scar_h",
        "name": "SCAR-H | Gamma Emerald",
        "rarity": "legendary"
    },
    {
        "id": "cs2_scar_l_neon_rider",
        "gun": "tacz:scar_l",
        "name": "SCAR-L | Neon Rider",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_aks74u_printstream",
        "gun": "suffuse:aks74u",
        "name": "AKS-74U | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_an94_printstream",
        "gun": "suffuse:an94",
        "name": "AN-94 | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_ar57_fade",
        "gun": "suffuse:ar57",
        "name": "AR-57 | Fade",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_ash12_emerald",
        "gun": "suffuse:ash12",
        "name": "ASh-12 | Gamma Emerald",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_ash12_printstream",
        "gun": "suffuse:ash12",
        "name": "ASh-12 | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_aw50_printstream",
        "gun": "suffuse:aw50",
        "name": "AW50 | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_axmc_neon_rider",
        "gun": "suffuse:axmc",
        "name": "AXMC | Neon Rider",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_axsr_asiimov",
        "gun": "suffuse:axsr",
        "name": "AXSR | Asiimov",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_famas_printstream",
        "gun": "suffuse:famas",
        "name": "FAMAS | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_gepardpdw_printstream",
        "gun": "suffuse:gepardpdw",
        "name": "Gepard PDW | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_gm6_fade",
        "gun": "suffuse:gm6",
        "name": "GM6 Lynx | Fade",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_kacpdw_emerald",
        "gun": "suffuse:kacpdw",
        "name": "KAC PDW | Gamma Emerald",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_kacpdw_printstream",
        "gun": "suffuse:kacpdw",
        "name": "KAC PDW | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_ks23m_printstream",
        "gun": "suffuse:ks23m",
        "name": "KS-23M | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_l115a3_neon_rider",
        "gun": "suffuse:l115a3",
        "name": "L115A3 | Neon Rider",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_l119a2_asiimov",
        "gun": "suffuse:l119a2",
        "name": "L119A2 | Asiimov",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_m200_asiimov",
        "gun": "suffuse:m200",
        "name": "M200 Intervention | Asiimov",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_m200_neon_rider",
        "gun": "suffuse:m200",
        "name": "M200 Intervention | Neon Rider",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_mg338_printstream",
        "gun": "suffuse:mg338",
        "name": "MG 338 | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_mk47_asiimov",
        "gun": "suffuse:mk47",
        "name": "Mk47 Mutant | Asiimov",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_mk47_fade",
        "gun": "suffuse:mk47",
        "name": "Mk47 Mutant | Fade",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_mpdr_printstream",
        "gun": "suffuse:mpdr",
        "name": "MPDR | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_n4_fade",
        "gun": "suffuse:n4",
        "name": "Noveske N4 | Fade",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_pkp_emerald",
        "gun": "suffuse:pkp",
        "name": "PKP Pecheneg | Gamma Emerald",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_pkp_printstream",
        "gun": "suffuse:pkp",
        "name": "PKP Pecheneg | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_pp19_printstream",
        "gun": "suffuse:pp19",
        "name": "PP-19 Bizon | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_python_neon_rider",
        "gun": "suffuse:python",
        "name": "Colt Python | Neon Rider",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_qbz191_asiimov",
        "gun": "suffuse:qbz191",
        "name": "QBZ-191 | Asiimov",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_qbz951_printstream",
        "gun": "suffuse:qbz951",
        "name": "QBZ-95-1 | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_rm277_printstream",
        "gun": "suffuse:rm277",
        "name": "RM277 | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_spas12_fade",
        "gun": "suffuse:spas12",
        "name": "SPAS-12 | Fade",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_svd_asiimov",
        "gun": "suffuse:svd",
        "name": "SVD Dragunov | Asiimov",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_svd_emerald",
        "gun": "suffuse:svd",
        "name": "SVD Dragunov | Gamma Emerald",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_sw_686_printstream",
        "gun": "suffuse:sw_686",
        "name": "S&W 686 | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_tec9_neon_rider",
        "gun": "suffuse:tec9",
        "name": "TEC-9 | Neon Rider",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_tt33_asiimov",
        "gun": "suffuse:tt33",
        "name": "TT-33 | Asiimov",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_tti2011_fade",
        "gun": "suffuse:tti2011",
        "name": "TTI 2011 | Fade",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_tti2011_printstream",
        "gun": "suffuse:tti2011",
        "name": "TTI 2011 | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_ump45_printstream",
        "gun": "suffuse:ump45",
        "name": "UMP-45 | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_usp45_fade",
        "gun": "suffuse:usp45",
        "name": "USP-45 | Fade",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_usp45_printstream",
        "gun": "suffuse:usp45",
        "name": "USP-45 | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_viper2011_printstream",
        "gun": "suffuse:viper2011",
        "name": "Viper 2011 | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_xm7_fade",
        "gun": "suffuse:xm7",
        "name": "XM7 | Fade",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sks_tactical_asiimov",
        "gun": "tacz:sks_tactical",
        "name": "SKS Tactical | Asiimov",
        "rarity": "legendary"
    },
    {
        "id": "cs2_spas_12_fade",
        "gun": "tacz:spas_12",
        "name": "SPAS-12 | Fade",
        "rarity": "legendary"
    },
    {
        "id": "cs2_spr15hb_asiimov",
        "gun": "tacz:spr15hb",
        "name": "SPR-15 HB | Asiimov",
        "rarity": "legendary"
    },
    {
        "id": "cs2_taurus500_printstream",
        "gun": "tacz:taurus500",
        "name": "Taurus .500 | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_type_81_neon_rider",
        "gun": "tacz:type_81",
        "name": "Type 81 | Neon Rider",
        "rarity": "legendary"
    },
    {
        "id": "cs2_ump45_neon_rider",
        "gun": "tacz:ump45",
        "name": "UMP-45 | Neon Rider",
        "rarity": "legendary"
    },
    {
        "id": "cs2_uzi_printstream",
        "gun": "tacz:uzi",
        "name": "UZI | Printstream",
        "rarity": "legendary"
    }
];

const CS2_ALL_SKINS = [
    {
        "id": "cs2_aa12_printstream",
        "gun": "tacz:aa12",
        "name": "AA-12 | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_aa12_vulcan",
        "gun": "tacz:aa12",
        "name": "AA-12 | Vulcan",
        "rarity": "epic"
    },
    {
        "id": "cs2_ai_awp_asiimov",
        "gun": "tacz:ai_awp",
        "name": "AWP | Asiimov",
        "rarity": "legendary"
    },
    {
        "id": "cs2_ai_awp_fade",
        "gun": "tacz:ai_awp",
        "name": "AWP | Fade",
        "rarity": "legendary"
    },
    {
        "id": "cs2_ai_awp_sapphire",
        "gun": "tacz:ai_awp",
        "name": "AWP | Doppler Sapphire",
        "rarity": "epic"
    },
    {
        "id": "cs2_ak47_asiimov",
        "gun": "tacz:ak47",
        "name": "AK-47 | Asiimov",
        "rarity": "legendary"
    },
    {
        "id": "cs2_ak47_blue_gem",
        "gun": "tacz:ak47",
        "name": "AK-47 | Case Hardened",
        "rarity": "epic"
    },
    {
        "id": "cs2_ak47_printstream",
        "gun": "tacz:ak47",
        "name": "AK-47 | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_aug_asiimov",
        "gun": "tacz:aug",
        "name": "AUG A3 | Asiimov",
        "rarity": "legendary"
    },
    {
        "id": "cs2_aug_blaze",
        "gun": "tacz:aug",
        "name": "AUG A3 | Blaze",
        "rarity": "rare"
    },
    {
        "id": "cs2_b93r_blaze",
        "gun": "tacz:b93r",
        "name": "Beretta 93R | Blaze",
        "rarity": "rare"
    },
    {
        "id": "cs2_b93r_sapphire",
        "gun": "tacz:b93r",
        "name": "Beretta 93R | Doppler Sapphire",
        "rarity": "epic"
    },
    {
        "id": "cs2_cz75_neon_rider",
        "gun": "tacz:cz75",
        "name": "CZ-75 | Neon Rider",
        "rarity": "legendary"
    },
    {
        "id": "cs2_cz75_sapphire",
        "gun": "tacz:cz75",
        "name": "CZ-75 | Doppler Sapphire",
        "rarity": "epic"
    },
    {
        "id": "cs2_deagle_blaze",
        "gun": "tacz:deagle",
        "name": "Desert Eagle | Blaze",
        "rarity": "rare"
    },
    {
        "id": "cs2_deagle_blue_gem",
        "gun": "tacz:deagle",
        "name": "Desert Eagle | Case Hardened",
        "rarity": "epic"
    },
    {
        "id": "cs2_deagle_printstream",
        "gun": "tacz:deagle",
        "name": "Desert Eagle | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_fn_evolys_neon_rider",
        "gun": "tacz:fn_evolys",
        "name": "FN Evolys | Neon Rider",
        "rarity": "legendary"
    },
    {
        "id": "cs2_fn_evolys_sapphire",
        "gun": "tacz:fn_evolys",
        "name": "FN Evolys | Doppler Sapphire",
        "rarity": "epic"
    },
    {
        "id": "cs2_fn_fal_printstream",
        "gun": "tacz:fn_fal",
        "name": "FN FAL | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_fn_fal_vulcan",
        "gun": "tacz:fn_fal",
        "name": "FN FAL | Vulcan",
        "rarity": "epic"
    },
    {
        "id": "cs2_g36k_blaze",
        "gun": "tacz:g36k",
        "name": "G36K | Blaze",
        "rarity": "rare"
    },
    {
        "id": "cs2_g36k_sapphire",
        "gun": "tacz:g36k",
        "name": "G36K | Doppler Sapphire",
        "rarity": "epic"
    },
    {
        "id": "cs2_glock_17_printstream",
        "gun": "tacz:glock_17",
        "name": "Glock-17 | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_glock_17_sapphire",
        "gun": "tacz:glock_17",
        "name": "Glock-17 | Doppler Sapphire",
        "rarity": "epic"
    },
    {
        "id": "cs2_hk416d_emerald",
        "gun": "tacz:hk416d",
        "name": "HK416D | Gamma Emerald",
        "rarity": "legendary"
    },
    {
        "id": "cs2_hk416d_printstream",
        "gun": "tacz:hk416d",
        "name": "HK416D | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_hk416d_vulcan",
        "gun": "tacz:hk416d",
        "name": "HK416D | Vulcan",
        "rarity": "epic"
    },
    {
        "id": "cs2_hk_g3_blue_gem",
        "gun": "tacz:hk_g3",
        "name": "HK G3 | Case Hardened",
        "rarity": "epic"
    },
    {
        "id": "cs2_hk_g3_sapphire",
        "gun": "tacz:hk_g3",
        "name": "HK G3 | Doppler Sapphire",
        "rarity": "epic"
    },
    {
        "id": "cs2_hk_mk23_asiimov",
        "gun": "tacz:hk_mk23",
        "name": "HK MK23 | Asiimov",
        "rarity": "legendary"
    },
    {
        "id": "cs2_hk_mk23_blaze",
        "gun": "tacz:hk_mk23",
        "name": "HK MK23 | Blaze",
        "rarity": "rare"
    },
    {
        "id": "cs2_hk_mp5a5_neon_rider",
        "gun": "tacz:hk_mp5a5",
        "name": "MP5A5 | Neon Rider",
        "rarity": "legendary"
    },
    {
        "id": "cs2_hk_mp5a5_sapphire",
        "gun": "tacz:hk_mp5a5",
        "name": "MP5A5 | Doppler Sapphire",
        "rarity": "epic"
    },
    {
        "id": "cs2_hk_mp5a5_vulcan",
        "gun": "tacz:hk_mp5a5",
        "name": "MP5A5 | Vulcan",
        "rarity": "epic"
    },
    {
        "id": "cs2_kar98_printstream",
        "gun": "tacz:kar98",
        "name": "Kar98k | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_kar98_sapphire",
        "gun": "tacz:kar98",
        "name": "Kar98k | Doppler Sapphire",
        "rarity": "epic"
    },
    {
        "id": "cs2_m1014_printstream",
        "gun": "tacz:m1014",
        "name": "M1014 | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_m1014_sapphire",
        "gun": "tacz:m1014",
        "name": "M1014 | Doppler Sapphire",
        "rarity": "epic"
    },
    {
        "id": "cs2_m107_blaze",
        "gun": "tacz:m107",
        "name": "M107 | Blaze",
        "rarity": "rare"
    },
    {
        "id": "cs2_m107_fade",
        "gun": "tacz:m107",
        "name": "M107 | Fade",
        "rarity": "legendary"
    },
    {
        "id": "cs2_m16a1_blaze",
        "gun": "tacz:m16a1",
        "name": "M16A1 | Blaze",
        "rarity": "rare"
    },
    {
        "id": "cs2_m16a1_fade",
        "gun": "tacz:m16a1",
        "name": "M16A1 | Fade",
        "rarity": "legendary"
    },
    {
        "id": "cs2_m16a4_printstream",
        "gun": "tacz:m16a4",
        "name": "M16A4 | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_m16a4_sapphire",
        "gun": "tacz:m16a4",
        "name": "M16A4 | Doppler Sapphire",
        "rarity": "epic"
    },
    {
        "id": "cs2_m1911_blaze",
        "gun": "tacz:m1911",
        "name": "M1911 | Blaze",
        "rarity": "rare"
    },
    {
        "id": "cs2_m1911_fade",
        "gun": "tacz:m1911",
        "name": "M1911 | Fade",
        "rarity": "legendary"
    },
    {
        "id": "cs2_m249_emerald",
        "gun": "tacz:m249",
        "name": "M249 | Gamma Emerald",
        "rarity": "legendary"
    },
    {
        "id": "cs2_m249_printstream",
        "gun": "tacz:m249",
        "name": "M249 | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_m4a1_fade",
        "gun": "tacz:m4a1",
        "name": "M4A1 | Fade",
        "rarity": "legendary"
    },
    {
        "id": "cs2_m4a1_neon_rider",
        "gun": "tacz:m4a1",
        "name": "M4A1 | Neon Rider",
        "rarity": "legendary"
    },
    {
        "id": "cs2_m4a1_printstream",
        "gun": "tacz:m4a1",
        "name": "M4A1 | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_m700_blue_gem",
        "gun": "tacz:m700",
        "name": "M700 | Case Hardened",
        "rarity": "epic"
    },
    {
        "id": "cs2_m700_sapphire",
        "gun": "tacz:m700",
        "name": "M700 | Doppler Sapphire",
        "rarity": "epic"
    },
    {
        "id": "cs2_m870_blue_gem",
        "gun": "tacz:m870",
        "name": "M870 | Case Hardened",
        "rarity": "epic"
    },
    {
        "id": "cs2_m870_sapphire",
        "gun": "tacz:m870",
        "name": "M870 | Doppler Sapphire",
        "rarity": "epic"
    },
    {
        "id": "cs2_m95_emerald",
        "gun": "tacz:m95",
        "name": "M95 | Gamma Emerald",
        "rarity": "legendary"
    },
    {
        "id": "cs2_m95_printstream",
        "gun": "tacz:m95",
        "name": "M95 | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_m9a4_emerald",
        "gun": "tacz:m9a4",
        "name": "M9A4 | Gamma Emerald",
        "rarity": "legendary"
    },
    {
        "id": "cs2_m9a4_printstream",
        "gun": "tacz:m9a4",
        "name": "M9A4 | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_mk14_blaze",
        "gun": "tacz:mk14",
        "name": "Mk14 EBR | Blaze",
        "rarity": "rare"
    },
    {
        "id": "cs2_mk14_sapphire",
        "gun": "tacz:mk14",
        "name": "Mk14 EBR | Doppler Sapphire",
        "rarity": "epic"
    },
    {
        "id": "cs2_p320_blaze",
        "gun": "tacz:p320",
        "name": "P320 | Blaze",
        "rarity": "rare"
    },
    {
        "id": "cs2_p320_printstream",
        "gun": "tacz:p320",
        "name": "P320 | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_p90_asiimov",
        "gun": "tacz:p90",
        "name": "P90 | Asiimov",
        "rarity": "legendary"
    },
    {
        "id": "cs2_p90_blaze",
        "gun": "tacz:p90",
        "name": "P90 | Blaze",
        "rarity": "rare"
    },
    {
        "id": "cs2_qbz_191_blaze",
        "gun": "tacz:qbz_191",
        "name": "QBZ-191 | Blaze",
        "rarity": "rare"
    },
    {
        "id": "cs2_qbz_191_printstream",
        "gun": "tacz:qbz_191",
        "name": "QBZ-191 | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_qbz_95_emerald",
        "gun": "tacz:qbz_95",
        "name": "QBZ-95 | Gamma Emerald",
        "rarity": "legendary"
    },
    {
        "id": "cs2_qbz_95_printstream",
        "gun": "tacz:qbz_95",
        "name": "QBZ-95 | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_rhino357_blaze",
        "gun": "tacz:rhino357",
        "name": "Rhino .357 | Blaze",
        "rarity": "rare"
    },
    {
        "id": "cs2_rhino357_sapphire",
        "gun": "tacz:rhino357",
        "name": "Rhino .357 | Doppler Sapphire",
        "rarity": "epic"
    },
    {
        "id": "cs2_rpk_blaze",
        "gun": "tacz:rpk",
        "name": "RPK | Blaze",
        "rarity": "rare"
    },
    {
        "id": "cs2_rpk_printstream",
        "gun": "tacz:rpk",
        "name": "RPK | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_scar_h_asiimov",
        "gun": "tacz:scar_h",
        "name": "SCAR-H | Asiimov",
        "rarity": "legendary"
    },
    {
        "id": "cs2_scar_h_blaze",
        "gun": "tacz:scar_h",
        "name": "SCAR-H | Blaze",
        "rarity": "rare"
    },
    {
        "id": "cs2_scar_h_emerald",
        "gun": "tacz:scar_h",
        "name": "SCAR-H | Gamma Emerald",
        "rarity": "legendary"
    },
    {
        "id": "cs2_scar_l_neon_rider",
        "gun": "tacz:scar_l",
        "name": "SCAR-L | Neon Rider",
        "rarity": "legendary"
    },
    {
        "id": "cs2_scar_l_sapphire",
        "gun": "tacz:scar_l",
        "name": "SCAR-L | Doppler Sapphire",
        "rarity": "epic"
    },
    {
        "id": "cs2_sf_aks74u_blaze",
        "gun": "suffuse:aks74u",
        "name": "AKS-74U | Blaze",
        "rarity": "rare"
    },
    {
        "id": "cs2_sf_aks74u_printstream",
        "gun": "suffuse:aks74u",
        "name": "AKS-74U | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_aks74u_vulcan",
        "gun": "suffuse:aks74u",
        "name": "AKS-74U | Vulcan",
        "rarity": "epic"
    },
    {
        "id": "cs2_sf_an94_printstream",
        "gun": "suffuse:an94",
        "name": "AN-94 | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_an94_sapphire",
        "gun": "suffuse:an94",
        "name": "AN-94 | Doppler Sapphire",
        "rarity": "epic"
    },
    {
        "id": "cs2_sf_ar57_blaze",
        "gun": "suffuse:ar57",
        "name": "AR-57 | Blaze",
        "rarity": "rare"
    },
    {
        "id": "cs2_sf_ar57_fade",
        "gun": "suffuse:ar57",
        "name": "AR-57 | Fade",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_ash12_emerald",
        "gun": "suffuse:ash12",
        "name": "ASh-12 | Gamma Emerald",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_ash12_printstream",
        "gun": "suffuse:ash12",
        "name": "ASh-12 | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_aw50_blaze",
        "gun": "suffuse:aw50",
        "name": "AW50 | Blaze",
        "rarity": "rare"
    },
    {
        "id": "cs2_sf_aw50_printstream",
        "gun": "suffuse:aw50",
        "name": "AW50 | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_axmc_neon_rider",
        "gun": "suffuse:axmc",
        "name": "AXMC | Neon Rider",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_axmc_sapphire",
        "gun": "suffuse:axmc",
        "name": "AXMC | Doppler Sapphire",
        "rarity": "epic"
    },
    {
        "id": "cs2_sf_axsr_asiimov",
        "gun": "suffuse:axsr",
        "name": "AXSR | Asiimov",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_axsr_blaze",
        "gun": "suffuse:axsr",
        "name": "AXSR | Blaze",
        "rarity": "rare"
    },
    {
        "id": "cs2_sf_dvl10_blaze",
        "gun": "suffuse:dvl10",
        "name": "DVL-10 | Blaze",
        "rarity": "rare"
    },
    {
        "id": "cs2_sf_dvl10_sapphire",
        "gun": "suffuse:dvl10",
        "name": "DVL-10 | Doppler Sapphire",
        "rarity": "epic"
    },
    {
        "id": "cs2_sf_famas_printstream",
        "gun": "suffuse:famas",
        "name": "FAMAS | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_famas_vulcan",
        "gun": "suffuse:famas",
        "name": "FAMAS | Vulcan",
        "rarity": "epic"
    },
    {
        "id": "cs2_sf_gen12_blue_gem",
        "gun": "suffuse:gen12",
        "name": "GEN-12 | Case Hardened",
        "rarity": "epic"
    },
    {
        "id": "cs2_sf_gen12_sapphire",
        "gun": "suffuse:gen12",
        "name": "GEN-12 | Doppler Sapphire",
        "rarity": "epic"
    },
    {
        "id": "cs2_sf_gepardpdw_printstream",
        "gun": "suffuse:gepardpdw",
        "name": "Gepard PDW | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_gepardpdw_sapphire",
        "gun": "suffuse:gepardpdw",
        "name": "Gepard PDW | Doppler Sapphire",
        "rarity": "epic"
    },
    {
        "id": "cs2_sf_gm6_blaze",
        "gun": "suffuse:gm6",
        "name": "GM6 Lynx | Blaze",
        "rarity": "rare"
    },
    {
        "id": "cs2_sf_gm6_fade",
        "gun": "suffuse:gm6",
        "name": "GM6 Lynx | Fade",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_kacpdw_emerald",
        "gun": "suffuse:kacpdw",
        "name": "KAC PDW | Gamma Emerald",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_kacpdw_printstream",
        "gun": "suffuse:kacpdw",
        "name": "KAC PDW | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_ks23m_blaze",
        "gun": "suffuse:ks23m",
        "name": "KS-23M | Blaze",
        "rarity": "rare"
    },
    {
        "id": "cs2_sf_ks23m_printstream",
        "gun": "suffuse:ks23m",
        "name": "KS-23M | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_l115a3_neon_rider",
        "gun": "suffuse:l115a3",
        "name": "L115A3 | Neon Rider",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_l115a3_sapphire",
        "gun": "suffuse:l115a3",
        "name": "L115A3 | Doppler Sapphire",
        "rarity": "epic"
    },
    {
        "id": "cs2_sf_l119a2_asiimov",
        "gun": "suffuse:l119a2",
        "name": "L119A2 | Asiimov",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_l119a2_blaze",
        "gun": "suffuse:l119a2",
        "name": "L119A2 | Blaze",
        "rarity": "rare"
    },
    {
        "id": "cs2_sf_m200_asiimov",
        "gun": "suffuse:m200",
        "name": "M200 Intervention | Asiimov",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_m200_neon_rider",
        "gun": "suffuse:m200",
        "name": "M200 Intervention | Neon Rider",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_m200_sapphire",
        "gun": "suffuse:m200",
        "name": "M200 Intervention | Doppler Sapphire",
        "rarity": "epic"
    },
    {
        "id": "cs2_sf_mg338_printstream",
        "gun": "suffuse:mg338",
        "name": "MG 338 | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_mg338_vulcan",
        "gun": "suffuse:mg338",
        "name": "MG 338 | Vulcan",
        "rarity": "epic"
    },
    {
        "id": "cs2_sf_mk47_asiimov",
        "gun": "suffuse:mk47",
        "name": "Mk47 Mutant | Asiimov",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_mk47_fade",
        "gun": "suffuse:mk47",
        "name": "Mk47 Mutant | Fade",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_mk47_vulcan",
        "gun": "suffuse:mk47",
        "name": "Mk47 Mutant | Vulcan",
        "rarity": "epic"
    },
    {
        "id": "cs2_sf_mpdr_printstream",
        "gun": "suffuse:mpdr",
        "name": "MPDR | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_mpdr_sapphire",
        "gun": "suffuse:mpdr",
        "name": "MPDR | Doppler Sapphire",
        "rarity": "epic"
    },
    {
        "id": "cs2_sf_n4_blaze",
        "gun": "suffuse:n4",
        "name": "Noveske N4 | Blaze",
        "rarity": "rare"
    },
    {
        "id": "cs2_sf_n4_fade",
        "gun": "suffuse:n4",
        "name": "Noveske N4 | Fade",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_pkp_emerald",
        "gun": "suffuse:pkp",
        "name": "PKP Pecheneg | Gamma Emerald",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_pkp_printstream",
        "gun": "suffuse:pkp",
        "name": "PKP Pecheneg | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_pp19_blaze",
        "gun": "suffuse:pp19",
        "name": "PP-19 Bizon | Blaze",
        "rarity": "rare"
    },
    {
        "id": "cs2_sf_pp19_printstream",
        "gun": "suffuse:pp19",
        "name": "PP-19 Bizon | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_python_neon_rider",
        "gun": "suffuse:python",
        "name": "Colt Python | Neon Rider",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_python_sapphire",
        "gun": "suffuse:python",
        "name": "Colt Python | Doppler Sapphire",
        "rarity": "epic"
    },
    {
        "id": "cs2_sf_qbz191_asiimov",
        "gun": "suffuse:qbz191",
        "name": "QBZ-191 | Asiimov",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_qbz191_blaze",
        "gun": "suffuse:qbz191",
        "name": "QBZ-191 | Blaze",
        "rarity": "rare"
    },
    {
        "id": "cs2_sf_qbz192_blaze",
        "gun": "suffuse:qbz192",
        "name": "QBZ-192 | Blaze",
        "rarity": "rare"
    },
    {
        "id": "cs2_sf_qbz192_sapphire",
        "gun": "suffuse:qbz192",
        "name": "QBZ-192 | Doppler Sapphire",
        "rarity": "epic"
    },
    {
        "id": "cs2_sf_qbz951_printstream",
        "gun": "suffuse:qbz951",
        "name": "QBZ-95-1 | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_qbz951_vulcan",
        "gun": "suffuse:qbz951",
        "name": "QBZ-95-1 | Vulcan",
        "rarity": "epic"
    },
    {
        "id": "cs2_sf_qsz92g_blue_gem",
        "gun": "suffuse:qsz92g",
        "name": "QSZ-92G | Case Hardened",
        "rarity": "epic"
    },
    {
        "id": "cs2_sf_qsz92g_sapphire",
        "gun": "suffuse:qsz92g",
        "name": "QSZ-92G | Doppler Sapphire",
        "rarity": "epic"
    },
    {
        "id": "cs2_sf_rm277_printstream",
        "gun": "suffuse:rm277",
        "name": "RM277 | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_rm277_sapphire",
        "gun": "suffuse:rm277",
        "name": "RM277 | Doppler Sapphire",
        "rarity": "epic"
    },
    {
        "id": "cs2_sf_spas12_blaze",
        "gun": "suffuse:spas12",
        "name": "SPAS-12 | Blaze",
        "rarity": "rare"
    },
    {
        "id": "cs2_sf_spas12_fade",
        "gun": "suffuse:spas12",
        "name": "SPAS-12 | Fade",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_svd_asiimov",
        "gun": "suffuse:svd",
        "name": "SVD Dragunov | Asiimov",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_svd_blue_gem",
        "gun": "suffuse:svd",
        "name": "SVD Dragunov | Case Hardened",
        "rarity": "epic"
    },
    {
        "id": "cs2_sf_svd_emerald",
        "gun": "suffuse:svd",
        "name": "SVD Dragunov | Gamma Emerald",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_sw_686_blaze",
        "gun": "suffuse:sw_686",
        "name": "S&W 686 | Blaze",
        "rarity": "rare"
    },
    {
        "id": "cs2_sf_sw_686_printstream",
        "gun": "suffuse:sw_686",
        "name": "S&W 686 | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_tec9_neon_rider",
        "gun": "suffuse:tec9",
        "name": "TEC-9 | Neon Rider",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_tec9_sapphire",
        "gun": "suffuse:tec9",
        "name": "TEC-9 | Doppler Sapphire",
        "rarity": "epic"
    },
    {
        "id": "cs2_sf_tt33_asiimov",
        "gun": "suffuse:tt33",
        "name": "TT-33 | Asiimov",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_tt33_blaze",
        "gun": "suffuse:tt33",
        "name": "TT-33 | Blaze",
        "rarity": "rare"
    },
    {
        "id": "cs2_sf_tti2011_blaze",
        "gun": "suffuse:tti2011",
        "name": "TTI 2011 | Blaze",
        "rarity": "rare"
    },
    {
        "id": "cs2_sf_tti2011_fade",
        "gun": "suffuse:tti2011",
        "name": "TTI 2011 | Fade",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_tti2011_printstream",
        "gun": "suffuse:tti2011",
        "name": "TTI 2011 | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_ump45_printstream",
        "gun": "suffuse:ump45",
        "name": "UMP-45 | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_ump45_vulcan",
        "gun": "suffuse:ump45",
        "name": "UMP-45 | Vulcan",
        "rarity": "epic"
    },
    {
        "id": "cs2_sf_usp45_fade",
        "gun": "suffuse:usp45",
        "name": "USP-45 | Fade",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_usp45_printstream",
        "gun": "suffuse:usp45",
        "name": "USP-45 | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_usp45_sapphire",
        "gun": "suffuse:usp45",
        "name": "USP-45 | Doppler Sapphire",
        "rarity": "epic"
    },
    {
        "id": "cs2_sf_viper2011_printstream",
        "gun": "suffuse:viper2011",
        "name": "Viper 2011 | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sf_viper2011_sapphire",
        "gun": "suffuse:viper2011",
        "name": "Viper 2011 | Doppler Sapphire",
        "rarity": "epic"
    },
    {
        "id": "cs2_sf_xm7_blaze",
        "gun": "suffuse:xm7",
        "name": "XM7 | Blaze",
        "rarity": "rare"
    },
    {
        "id": "cs2_sf_xm7_fade",
        "gun": "suffuse:xm7",
        "name": "XM7 | Fade",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sks_tactical_asiimov",
        "gun": "tacz:sks_tactical",
        "name": "SKS Tactical | Asiimov",
        "rarity": "legendary"
    },
    {
        "id": "cs2_sks_tactical_blaze",
        "gun": "tacz:sks_tactical",
        "name": "SKS Tactical | Blaze",
        "rarity": "rare"
    },
    {
        "id": "cs2_spas_12_blaze",
        "gun": "tacz:spas_12",
        "name": "SPAS-12 | Blaze",
        "rarity": "rare"
    },
    {
        "id": "cs2_spas_12_fade",
        "gun": "tacz:spas_12",
        "name": "SPAS-12 | Fade",
        "rarity": "legendary"
    },
    {
        "id": "cs2_spr15hb_asiimov",
        "gun": "tacz:spr15hb",
        "name": "SPR-15 HB | Asiimov",
        "rarity": "legendary"
    },
    {
        "id": "cs2_spr15hb_blaze",
        "gun": "tacz:spr15hb",
        "name": "SPR-15 HB | Blaze",
        "rarity": "rare"
    },
    {
        "id": "cs2_taurus500_printstream",
        "gun": "tacz:taurus500",
        "name": "Taurus .500 | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_taurus500_vulcan",
        "gun": "tacz:taurus500",
        "name": "Taurus .500 | Vulcan",
        "rarity": "epic"
    },
    {
        "id": "cs2_type_81_neon_rider",
        "gun": "tacz:type_81",
        "name": "Type 81 | Neon Rider",
        "rarity": "legendary"
    },
    {
        "id": "cs2_type_81_sapphire",
        "gun": "tacz:type_81",
        "name": "Type 81 | Doppler Sapphire",
        "rarity": "epic"
    },
    {
        "id": "cs2_ump45_neon_rider",
        "gun": "tacz:ump45",
        "name": "UMP-45 | Neon Rider",
        "rarity": "legendary"
    },
    {
        "id": "cs2_ump45_sapphire",
        "gun": "tacz:ump45",
        "name": "UMP-45 | Doppler Sapphire",
        "rarity": "epic"
    },
    {
        "id": "cs2_uzi_printstream",
        "gun": "tacz:uzi",
        "name": "UZI | Printstream",
        "rarity": "legendary"
    },
    {
        "id": "cs2_uzi_vulcan",
        "gun": "tacz:uzi",
        "name": "UZI | Vulcan",
        "rarity": "epic"
    },
    {
        "id": "cs2_vector45_blaze",
        "gun": "tacz:vector45",
        "name": "Vector .45 | Blaze",
        "rarity": "rare"
    },
    {
        "id": "cs2_vector45_sapphire",
        "gun": "tacz:vector45",
        "name": "Vector .45 | Doppler Sapphire",
        "rarity": "epic"
    }
];

const CS2_GUNS_META = [
    {
        "gunId": "tacz:aa12",
        "displayName": "AA-12",
        "killSkins": [
            {
                "id": "cs2_aa12_vulcan",
                "name": "AA-12 | Vulcan",
                "rarity": "epic",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_aa12_printstream",
                "name": "AA-12 | Printstream",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "tacz:ak47",
        "displayName": "AK-47",
        "killSkins": [
            {
                "id": "cs2_ak47_blue_gem",
                "name": "AK-47 | Case Hardened",
                "rarity": "epic",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_ak47_asiimov",
                "name": "AK-47 | Asiimov",
                "rarity": "legendary"
            },
            {
                "id": "cs2_ak47_printstream",
                "name": "AK-47 | Printstream",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "suffuse:aks74u",
        "displayName": "AKS-74U",
        "killSkins": [
            {
                "id": "cs2_sf_aks74u_blaze",
                "name": "AKS-74U | Blaze",
                "rarity": "rare",
                "kills": 50
            },
            {
                "id": "cs2_sf_aks74u_vulcan",
                "name": "AKS-74U | Vulcan",
                "rarity": "epic",
                "kills": 100
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_sf_aks74u_printstream",
                "name": "AKS-74U | Printstream",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "suffuse:an94",
        "displayName": "AN-94",
        "killSkins": [
            {
                "id": "cs2_sf_an94_sapphire",
                "name": "AN-94 | Doppler Sapphire",
                "rarity": "epic",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_sf_an94_printstream",
                "name": "AN-94 | Printstream",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "suffuse:ar57",
        "displayName": "AR-57",
        "killSkins": [
            {
                "id": "cs2_sf_ar57_blaze",
                "name": "AR-57 | Blaze",
                "rarity": "rare",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_sf_ar57_fade",
                "name": "AR-57 | Fade",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "suffuse:ash12",
        "displayName": "ASh-12",
        "killSkins": [],
        "caseSkins": [
            {
                "id": "cs2_sf_ash12_emerald",
                "name": "ASh-12 | Gamma Emerald",
                "rarity": "legendary"
            },
            {
                "id": "cs2_sf_ash12_printstream",
                "name": "ASh-12 | Printstream",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "tacz:aug",
        "displayName": "AUG A3",
        "killSkins": [
            {
                "id": "cs2_aug_blaze",
                "name": "AUG A3 | Blaze",
                "rarity": "rare",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_aug_asiimov",
                "name": "AUG A3 | Asiimov",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "suffuse:aw50",
        "displayName": "AW50",
        "killSkins": [
            {
                "id": "cs2_sf_aw50_blaze",
                "name": "AW50 | Blaze",
                "rarity": "rare",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_sf_aw50_printstream",
                "name": "AW50 | Printstream",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "tacz:ai_awp",
        "displayName": "AWP",
        "killSkins": [
            {
                "id": "cs2_ai_awp_sapphire",
                "name": "AWP | Doppler Sapphire",
                "rarity": "epic",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_ai_awp_asiimov",
                "name": "AWP | Asiimov",
                "rarity": "legendary"
            },
            {
                "id": "cs2_ai_awp_fade",
                "name": "AWP | Fade",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "suffuse:axmc",
        "displayName": "AXMC",
        "killSkins": [
            {
                "id": "cs2_sf_axmc_sapphire",
                "name": "AXMC | Doppler Sapphire",
                "rarity": "epic",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_sf_axmc_neon_rider",
                "name": "AXMC | Neon Rider",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "suffuse:axsr",
        "displayName": "AXSR",
        "killSkins": [
            {
                "id": "cs2_sf_axsr_blaze",
                "name": "AXSR | Blaze",
                "rarity": "rare",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_sf_axsr_asiimov",
                "name": "AXSR | Asiimov",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "tacz:b93r",
        "displayName": "Beretta 93R",
        "killSkins": [
            {
                "id": "cs2_b93r_blaze",
                "name": "Beretta 93R | Blaze",
                "rarity": "rare",
                "kills": 50
            },
            {
                "id": "cs2_b93r_sapphire",
                "name": "Beretta 93R | Doppler Sapphire",
                "rarity": "epic",
                "kills": 100
            }
        ],
        "caseSkins": []
    },
    {
        "gunId": "suffuse:python",
        "displayName": "Colt Python",
        "killSkins": [
            {
                "id": "cs2_sf_python_sapphire",
                "name": "Colt Python | Doppler Sapphire",
                "rarity": "epic",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_sf_python_neon_rider",
                "name": "Colt Python | Neon Rider",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "tacz:cz75",
        "displayName": "CZ-75",
        "killSkins": [
            {
                "id": "cs2_cz75_sapphire",
                "name": "CZ-75 | Doppler Sapphire",
                "rarity": "epic",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_cz75_neon_rider",
                "name": "CZ-75 | Neon Rider",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "tacz:deagle",
        "displayName": "Desert Eagle",
        "killSkins": [
            {
                "id": "cs2_deagle_blaze",
                "name": "Desert Eagle | Blaze",
                "rarity": "rare",
                "kills": 50
            },
            {
                "id": "cs2_deagle_blue_gem",
                "name": "Desert Eagle | Case Hardened",
                "rarity": "epic",
                "kills": 100
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_deagle_printstream",
                "name": "Desert Eagle | Printstream",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "suffuse:dvl10",
        "displayName": "DVL-10",
        "killSkins": [
            {
                "id": "cs2_sf_dvl10_blaze",
                "name": "DVL-10 | Blaze",
                "rarity": "rare",
                "kills": 50
            },
            {
                "id": "cs2_sf_dvl10_sapphire",
                "name": "DVL-10 | Doppler Sapphire",
                "rarity": "epic",
                "kills": 100
            }
        ],
        "caseSkins": []
    },
    {
        "gunId": "suffuse:famas",
        "displayName": "FAMAS",
        "killSkins": [
            {
                "id": "cs2_sf_famas_vulcan",
                "name": "FAMAS | Vulcan",
                "rarity": "epic",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_sf_famas_printstream",
                "name": "FAMAS | Printstream",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "tacz:fn_evolys",
        "displayName": "FN Evolys",
        "killSkins": [
            {
                "id": "cs2_fn_evolys_sapphire",
                "name": "FN Evolys | Doppler Sapphire",
                "rarity": "epic",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_fn_evolys_neon_rider",
                "name": "FN Evolys | Neon Rider",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "tacz:fn_fal",
        "displayName": "FN FAL",
        "killSkins": [
            {
                "id": "cs2_fn_fal_vulcan",
                "name": "FN FAL | Vulcan",
                "rarity": "epic",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_fn_fal_printstream",
                "name": "FN FAL | Printstream",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "tacz:g36k",
        "displayName": "G36K",
        "killSkins": [
            {
                "id": "cs2_g36k_blaze",
                "name": "G36K | Blaze",
                "rarity": "rare",
                "kills": 50
            },
            {
                "id": "cs2_g36k_sapphire",
                "name": "G36K | Doppler Sapphire",
                "rarity": "epic",
                "kills": 100
            }
        ],
        "caseSkins": []
    },
    {
        "gunId": "suffuse:gen12",
        "displayName": "GEN-12",
        "killSkins": [
            {
                "id": "cs2_sf_gen12_blue_gem",
                "name": "GEN-12 | Case Hardened",
                "rarity": "epic",
                "kills": 50
            },
            {
                "id": "cs2_sf_gen12_sapphire",
                "name": "GEN-12 | Doppler Sapphire",
                "rarity": "epic",
                "kills": 100
            }
        ],
        "caseSkins": []
    },
    {
        "gunId": "suffuse:gepardpdw",
        "displayName": "Gepard PDW",
        "killSkins": [
            {
                "id": "cs2_sf_gepardpdw_sapphire",
                "name": "Gepard PDW | Doppler Sapphire",
                "rarity": "epic",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_sf_gepardpdw_printstream",
                "name": "Gepard PDW | Printstream",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "tacz:glock_17",
        "displayName": "Glock-17",
        "killSkins": [
            {
                "id": "cs2_glock_17_sapphire",
                "name": "Glock-17 | Doppler Sapphire",
                "rarity": "epic",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_glock_17_printstream",
                "name": "Glock-17 | Printstream",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "suffuse:gm6",
        "displayName": "GM6 Lynx",
        "killSkins": [
            {
                "id": "cs2_sf_gm6_blaze",
                "name": "GM6 Lynx | Blaze",
                "rarity": "rare",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_sf_gm6_fade",
                "name": "GM6 Lynx | Fade",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "tacz:hk_g3",
        "displayName": "HK G3",
        "killSkins": [
            {
                "id": "cs2_hk_g3_blue_gem",
                "name": "HK G3 | Case Hardened",
                "rarity": "epic",
                "kills": 50
            },
            {
                "id": "cs2_hk_g3_sapphire",
                "name": "HK G3 | Doppler Sapphire",
                "rarity": "epic",
                "kills": 100
            }
        ],
        "caseSkins": []
    },
    {
        "gunId": "tacz:hk_mk23",
        "displayName": "HK MK23",
        "killSkins": [
            {
                "id": "cs2_hk_mk23_blaze",
                "name": "HK MK23 | Blaze",
                "rarity": "rare",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_hk_mk23_asiimov",
                "name": "HK MK23 | Asiimov",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "tacz:hk416d",
        "displayName": "HK416D",
        "killSkins": [
            {
                "id": "cs2_hk416d_vulcan",
                "name": "HK416D | Vulcan",
                "rarity": "epic",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_hk416d_emerald",
                "name": "HK416D | Gamma Emerald",
                "rarity": "legendary"
            },
            {
                "id": "cs2_hk416d_printstream",
                "name": "HK416D | Printstream",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "suffuse:kacpdw",
        "displayName": "KAC PDW",
        "killSkins": [],
        "caseSkins": [
            {
                "id": "cs2_sf_kacpdw_emerald",
                "name": "KAC PDW | Gamma Emerald",
                "rarity": "legendary"
            },
            {
                "id": "cs2_sf_kacpdw_printstream",
                "name": "KAC PDW | Printstream",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "tacz:kar98",
        "displayName": "Kar98k",
        "killSkins": [
            {
                "id": "cs2_kar98_sapphire",
                "name": "Kar98k | Doppler Sapphire",
                "rarity": "epic",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_kar98_printstream",
                "name": "Kar98k | Printstream",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "suffuse:ks23m",
        "displayName": "KS-23M",
        "killSkins": [
            {
                "id": "cs2_sf_ks23m_blaze",
                "name": "KS-23M | Blaze",
                "rarity": "rare",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_sf_ks23m_printstream",
                "name": "KS-23M | Printstream",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "suffuse:l115a3",
        "displayName": "L115A3",
        "killSkins": [
            {
                "id": "cs2_sf_l115a3_sapphire",
                "name": "L115A3 | Doppler Sapphire",
                "rarity": "epic",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_sf_l115a3_neon_rider",
                "name": "L115A3 | Neon Rider",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "suffuse:l119a2",
        "displayName": "L119A2",
        "killSkins": [
            {
                "id": "cs2_sf_l119a2_blaze",
                "name": "L119A2 | Blaze",
                "rarity": "rare",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_sf_l119a2_asiimov",
                "name": "L119A2 | Asiimov",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "tacz:m1014",
        "displayName": "M1014",
        "killSkins": [
            {
                "id": "cs2_m1014_sapphire",
                "name": "M1014 | Doppler Sapphire",
                "rarity": "epic",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_m1014_printstream",
                "name": "M1014 | Printstream",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "tacz:m107",
        "displayName": "M107",
        "killSkins": [
            {
                "id": "cs2_m107_blaze",
                "name": "M107 | Blaze",
                "rarity": "rare",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_m107_fade",
                "name": "M107 | Fade",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "tacz:m16a1",
        "displayName": "M16A1",
        "killSkins": [
            {
                "id": "cs2_m16a1_blaze",
                "name": "M16A1 | Blaze",
                "rarity": "rare",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_m16a1_fade",
                "name": "M16A1 | Fade",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "tacz:m16a4",
        "displayName": "M16A4",
        "killSkins": [
            {
                "id": "cs2_m16a4_sapphire",
                "name": "M16A4 | Doppler Sapphire",
                "rarity": "epic",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_m16a4_printstream",
                "name": "M16A4 | Printstream",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "tacz:m1911",
        "displayName": "M1911",
        "killSkins": [
            {
                "id": "cs2_m1911_blaze",
                "name": "M1911 | Blaze",
                "rarity": "rare",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_m1911_fade",
                "name": "M1911 | Fade",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "suffuse:m200",
        "displayName": "M200 Intervention",
        "killSkins": [
            {
                "id": "cs2_sf_m200_sapphire",
                "name": "M200 Intervention | Doppler Sapphire",
                "rarity": "epic",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_sf_m200_asiimov",
                "name": "M200 Intervention | Asiimov",
                "rarity": "legendary"
            },
            {
                "id": "cs2_sf_m200_neon_rider",
                "name": "M200 Intervention | Neon Rider",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "tacz:m249",
        "displayName": "M249",
        "killSkins": [],
        "caseSkins": [
            {
                "id": "cs2_m249_emerald",
                "name": "M249 | Gamma Emerald",
                "rarity": "legendary"
            },
            {
                "id": "cs2_m249_printstream",
                "name": "M249 | Printstream",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "tacz:m4a1",
        "displayName": "M4A1",
        "killSkins": [],
        "caseSkins": [
            {
                "id": "cs2_m4a1_fade",
                "name": "M4A1 | Fade",
                "rarity": "legendary"
            },
            {
                "id": "cs2_m4a1_neon_rider",
                "name": "M4A1 | Neon Rider",
                "rarity": "legendary"
            },
            {
                "id": "cs2_m4a1_printstream",
                "name": "M4A1 | Printstream",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "tacz:m700",
        "displayName": "M700",
        "killSkins": [
            {
                "id": "cs2_m700_blue_gem",
                "name": "M700 | Case Hardened",
                "rarity": "epic",
                "kills": 50
            },
            {
                "id": "cs2_m700_sapphire",
                "name": "M700 | Doppler Sapphire",
                "rarity": "epic",
                "kills": 100
            }
        ],
        "caseSkins": []
    },
    {
        "gunId": "tacz:m870",
        "displayName": "M870",
        "killSkins": [
            {
                "id": "cs2_m870_blue_gem",
                "name": "M870 | Case Hardened",
                "rarity": "epic",
                "kills": 50
            },
            {
                "id": "cs2_m870_sapphire",
                "name": "M870 | Doppler Sapphire",
                "rarity": "epic",
                "kills": 100
            }
        ],
        "caseSkins": []
    },
    {
        "gunId": "tacz:m95",
        "displayName": "M95",
        "killSkins": [],
        "caseSkins": [
            {
                "id": "cs2_m95_emerald",
                "name": "M95 | Gamma Emerald",
                "rarity": "legendary"
            },
            {
                "id": "cs2_m95_printstream",
                "name": "M95 | Printstream",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "tacz:m9a4",
        "displayName": "M9A4",
        "killSkins": [],
        "caseSkins": [
            {
                "id": "cs2_m9a4_emerald",
                "name": "M9A4 | Gamma Emerald",
                "rarity": "legendary"
            },
            {
                "id": "cs2_m9a4_printstream",
                "name": "M9A4 | Printstream",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "suffuse:mg338",
        "displayName": "MG 338",
        "killSkins": [
            {
                "id": "cs2_sf_mg338_vulcan",
                "name": "MG 338 | Vulcan",
                "rarity": "epic",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_sf_mg338_printstream",
                "name": "MG 338 | Printstream",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "tacz:mk14",
        "displayName": "Mk14 EBR",
        "killSkins": [
            {
                "id": "cs2_mk14_blaze",
                "name": "Mk14 EBR | Blaze",
                "rarity": "rare",
                "kills": 50
            },
            {
                "id": "cs2_mk14_sapphire",
                "name": "Mk14 EBR | Doppler Sapphire",
                "rarity": "epic",
                "kills": 100
            }
        ],
        "caseSkins": []
    },
    {
        "gunId": "suffuse:mk47",
        "displayName": "Mk47 Mutant",
        "killSkins": [
            {
                "id": "cs2_sf_mk47_vulcan",
                "name": "Mk47 Mutant | Vulcan",
                "rarity": "epic",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_sf_mk47_asiimov",
                "name": "Mk47 Mutant | Asiimov",
                "rarity": "legendary"
            },
            {
                "id": "cs2_sf_mk47_fade",
                "name": "Mk47 Mutant | Fade",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "tacz:hk_mp5a5",
        "displayName": "MP5A5",
        "killSkins": [
            {
                "id": "cs2_hk_mp5a5_sapphire",
                "name": "MP5A5 | Doppler Sapphire",
                "rarity": "epic",
                "kills": 50
            },
            {
                "id": "cs2_hk_mp5a5_vulcan",
                "name": "MP5A5 | Vulcan",
                "rarity": "epic",
                "kills": 100
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_hk_mp5a5_neon_rider",
                "name": "MP5A5 | Neon Rider",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "suffuse:mpdr",
        "displayName": "MPDR",
        "killSkins": [
            {
                "id": "cs2_sf_mpdr_sapphire",
                "name": "MPDR | Doppler Sapphire",
                "rarity": "epic",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_sf_mpdr_printstream",
                "name": "MPDR | Printstream",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "suffuse:n4",
        "displayName": "Noveske N4",
        "killSkins": [
            {
                "id": "cs2_sf_n4_blaze",
                "name": "Noveske N4 | Blaze",
                "rarity": "rare",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_sf_n4_fade",
                "name": "Noveske N4 | Fade",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "tacz:p320",
        "displayName": "P320",
        "killSkins": [
            {
                "id": "cs2_p320_blaze",
                "name": "P320 | Blaze",
                "rarity": "rare",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_p320_printstream",
                "name": "P320 | Printstream",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "tacz:p90",
        "displayName": "P90",
        "killSkins": [
            {
                "id": "cs2_p90_blaze",
                "name": "P90 | Blaze",
                "rarity": "rare",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_p90_asiimov",
                "name": "P90 | Asiimov",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "suffuse:pkp",
        "displayName": "PKP Pecheneg",
        "killSkins": [],
        "caseSkins": [
            {
                "id": "cs2_sf_pkp_emerald",
                "name": "PKP Pecheneg | Gamma Emerald",
                "rarity": "legendary"
            },
            {
                "id": "cs2_sf_pkp_printstream",
                "name": "PKP Pecheneg | Printstream",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "suffuse:pp19",
        "displayName": "PP-19 Bizon",
        "killSkins": [
            {
                "id": "cs2_sf_pp19_blaze",
                "name": "PP-19 Bizon | Blaze",
                "rarity": "rare",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_sf_pp19_printstream",
                "name": "PP-19 Bizon | Printstream",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "suffuse:qbz191",
        "displayName": "QBZ-191",
        "killSkins": [
            {
                "id": "cs2_sf_qbz191_blaze",
                "name": "QBZ-191 | Blaze",
                "rarity": "rare",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_sf_qbz191_asiimov",
                "name": "QBZ-191 | Asiimov",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "tacz:qbz_191",
        "displayName": "QBZ-191",
        "killSkins": [
            {
                "id": "cs2_qbz_191_blaze",
                "name": "QBZ-191 | Blaze",
                "rarity": "rare",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_qbz_191_printstream",
                "name": "QBZ-191 | Printstream",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "suffuse:qbz192",
        "displayName": "QBZ-192",
        "killSkins": [
            {
                "id": "cs2_sf_qbz192_blaze",
                "name": "QBZ-192 | Blaze",
                "rarity": "rare",
                "kills": 50
            },
            {
                "id": "cs2_sf_qbz192_sapphire",
                "name": "QBZ-192 | Doppler Sapphire",
                "rarity": "epic",
                "kills": 100
            }
        ],
        "caseSkins": []
    },
    {
        "gunId": "tacz:qbz_95",
        "displayName": "QBZ-95",
        "killSkins": [],
        "caseSkins": [
            {
                "id": "cs2_qbz_95_emerald",
                "name": "QBZ-95 | Gamma Emerald",
                "rarity": "legendary"
            },
            {
                "id": "cs2_qbz_95_printstream",
                "name": "QBZ-95 | Printstream",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "suffuse:qbz951",
        "displayName": "QBZ-95-1",
        "killSkins": [
            {
                "id": "cs2_sf_qbz951_vulcan",
                "name": "QBZ-95-1 | Vulcan",
                "rarity": "epic",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_sf_qbz951_printstream",
                "name": "QBZ-95-1 | Printstream",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "suffuse:qsz92g",
        "displayName": "QSZ-92G",
        "killSkins": [
            {
                "id": "cs2_sf_qsz92g_blue_gem",
                "name": "QSZ-92G | Case Hardened",
                "rarity": "epic",
                "kills": 50
            },
            {
                "id": "cs2_sf_qsz92g_sapphire",
                "name": "QSZ-92G | Doppler Sapphire",
                "rarity": "epic",
                "kills": 100
            }
        ],
        "caseSkins": []
    },
    {
        "gunId": "tacz:rhino357",
        "displayName": "Rhino .357",
        "killSkins": [
            {
                "id": "cs2_rhino357_blaze",
                "name": "Rhino .357 | Blaze",
                "rarity": "rare",
                "kills": 50
            },
            {
                "id": "cs2_rhino357_sapphire",
                "name": "Rhino .357 | Doppler Sapphire",
                "rarity": "epic",
                "kills": 100
            }
        ],
        "caseSkins": []
    },
    {
        "gunId": "suffuse:rm277",
        "displayName": "RM277",
        "killSkins": [
            {
                "id": "cs2_sf_rm277_sapphire",
                "name": "RM277 | Doppler Sapphire",
                "rarity": "epic",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_sf_rm277_printstream",
                "name": "RM277 | Printstream",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "tacz:rpk",
        "displayName": "RPK",
        "killSkins": [
            {
                "id": "cs2_rpk_blaze",
                "name": "RPK | Blaze",
                "rarity": "rare",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_rpk_printstream",
                "name": "RPK | Printstream",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "suffuse:sw_686",
        "displayName": "S&W 686",
        "killSkins": [
            {
                "id": "cs2_sf_sw_686_blaze",
                "name": "S&W 686 | Blaze",
                "rarity": "rare",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_sf_sw_686_printstream",
                "name": "S&W 686 | Printstream",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "tacz:scar_h",
        "displayName": "SCAR-H",
        "killSkins": [
            {
                "id": "cs2_scar_h_blaze",
                "name": "SCAR-H | Blaze",
                "rarity": "rare",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_scar_h_asiimov",
                "name": "SCAR-H | Asiimov",
                "rarity": "legendary"
            },
            {
                "id": "cs2_scar_h_emerald",
                "name": "SCAR-H | Gamma Emerald",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "tacz:scar_l",
        "displayName": "SCAR-L",
        "killSkins": [
            {
                "id": "cs2_scar_l_sapphire",
                "name": "SCAR-L | Doppler Sapphire",
                "rarity": "epic",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_scar_l_neon_rider",
                "name": "SCAR-L | Neon Rider",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "tacz:sks_tactical",
        "displayName": "SKS Tactical",
        "killSkins": [
            {
                "id": "cs2_sks_tactical_blaze",
                "name": "SKS Tactical | Blaze",
                "rarity": "rare",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_sks_tactical_asiimov",
                "name": "SKS Tactical | Asiimov",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "suffuse:spas12",
        "displayName": "SPAS-12",
        "killSkins": [
            {
                "id": "cs2_sf_spas12_blaze",
                "name": "SPAS-12 | Blaze",
                "rarity": "rare",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_sf_spas12_fade",
                "name": "SPAS-12 | Fade",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "tacz:spas_12",
        "displayName": "SPAS-12",
        "killSkins": [
            {
                "id": "cs2_spas_12_blaze",
                "name": "SPAS-12 | Blaze",
                "rarity": "rare",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_spas_12_fade",
                "name": "SPAS-12 | Fade",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "tacz:spr15hb",
        "displayName": "SPR-15 HB",
        "killSkins": [
            {
                "id": "cs2_spr15hb_blaze",
                "name": "SPR-15 HB | Blaze",
                "rarity": "rare",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_spr15hb_asiimov",
                "name": "SPR-15 HB | Asiimov",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "suffuse:svd",
        "displayName": "SVD Dragunov",
        "killSkins": [
            {
                "id": "cs2_sf_svd_blue_gem",
                "name": "SVD Dragunov | Case Hardened",
                "rarity": "epic",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_sf_svd_asiimov",
                "name": "SVD Dragunov | Asiimov",
                "rarity": "legendary"
            },
            {
                "id": "cs2_sf_svd_emerald",
                "name": "SVD Dragunov | Gamma Emerald",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "tacz:taurus500",
        "displayName": "Taurus .500",
        "killSkins": [
            {
                "id": "cs2_taurus500_vulcan",
                "name": "Taurus .500 | Vulcan",
                "rarity": "epic",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_taurus500_printstream",
                "name": "Taurus .500 | Printstream",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "suffuse:tec9",
        "displayName": "TEC-9",
        "killSkins": [
            {
                "id": "cs2_sf_tec9_sapphire",
                "name": "TEC-9 | Doppler Sapphire",
                "rarity": "epic",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_sf_tec9_neon_rider",
                "name": "TEC-9 | Neon Rider",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "suffuse:tt33",
        "displayName": "TT-33",
        "killSkins": [
            {
                "id": "cs2_sf_tt33_blaze",
                "name": "TT-33 | Blaze",
                "rarity": "rare",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_sf_tt33_asiimov",
                "name": "TT-33 | Asiimov",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "suffuse:tti2011",
        "displayName": "TTI 2011",
        "killSkins": [
            {
                "id": "cs2_sf_tti2011_blaze",
                "name": "TTI 2011 | Blaze",
                "rarity": "rare",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_sf_tti2011_fade",
                "name": "TTI 2011 | Fade",
                "rarity": "legendary"
            },
            {
                "id": "cs2_sf_tti2011_printstream",
                "name": "TTI 2011 | Printstream",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "tacz:type_81",
        "displayName": "Type 81",
        "killSkins": [
            {
                "id": "cs2_type_81_sapphire",
                "name": "Type 81 | Doppler Sapphire",
                "rarity": "epic",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_type_81_neon_rider",
                "name": "Type 81 | Neon Rider",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "suffuse:ump45",
        "displayName": "UMP-45",
        "killSkins": [
            {
                "id": "cs2_sf_ump45_vulcan",
                "name": "UMP-45 | Vulcan",
                "rarity": "epic",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_sf_ump45_printstream",
                "name": "UMP-45 | Printstream",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "tacz:ump45",
        "displayName": "UMP-45",
        "killSkins": [
            {
                "id": "cs2_ump45_sapphire",
                "name": "UMP-45 | Doppler Sapphire",
                "rarity": "epic",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_ump45_neon_rider",
                "name": "UMP-45 | Neon Rider",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "suffuse:usp45",
        "displayName": "USP-45",
        "killSkins": [
            {
                "id": "cs2_sf_usp45_sapphire",
                "name": "USP-45 | Doppler Sapphire",
                "rarity": "epic",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_sf_usp45_fade",
                "name": "USP-45 | Fade",
                "rarity": "legendary"
            },
            {
                "id": "cs2_sf_usp45_printstream",
                "name": "USP-45 | Printstream",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "tacz:uzi",
        "displayName": "UZI",
        "killSkins": [
            {
                "id": "cs2_uzi_vulcan",
                "name": "UZI | Vulcan",
                "rarity": "epic",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_uzi_printstream",
                "name": "UZI | Printstream",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "tacz:vector45",
        "displayName": "Vector .45",
        "killSkins": [
            {
                "id": "cs2_vector45_blaze",
                "name": "Vector .45 | Blaze",
                "rarity": "rare",
                "kills": 50
            },
            {
                "id": "cs2_vector45_sapphire",
                "name": "Vector .45 | Doppler Sapphire",
                "rarity": "epic",
                "kills": 100
            }
        ],
        "caseSkins": []
    },
    {
        "gunId": "suffuse:viper2011",
        "displayName": "Viper 2011",
        "killSkins": [
            {
                "id": "cs2_sf_viper2011_sapphire",
                "name": "Viper 2011 | Doppler Sapphire",
                "rarity": "epic",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_sf_viper2011_printstream",
                "name": "Viper 2011 | Printstream",
                "rarity": "legendary"
            }
        ]
    },
    {
        "gunId": "suffuse:xm7",
        "displayName": "XM7",
        "killSkins": [
            {
                "id": "cs2_sf_xm7_blaze",
                "name": "XM7 | Blaze",
                "rarity": "rare",
                "kills": 50
            }
        ],
        "caseSkins": [
            {
                "id": "cs2_sf_xm7_fade",
                "name": "XM7 | Fade",
                "rarity": "legendary"
            }
        ]
    }
];

const CS2_BOSS_DROPS = {
    'minecraft:ender_dragon': 3,
    'minecraft:wither': 2,
    'minecraft:warden': 2,
    'cataclysm:ignis': 2,
    'cataclysm:netherite_monstrosity': 2,
    'cataclysm:the_harbinger': 2,
    'cataclysm:ender_guardian': 2,
    'cataclysm:the_leviathan': 2,
    'cataclysm:ancient_remnant': 2,
    'cataclysm:maledictus': 2,
    'cataclysm:scylla': 2,
    'mowziesmobs:ferrous_wroughtnaut': 1,
    'mowziesmobs:frostmaw': 1,
    'mowziesmobs:umvuthi': 1,
    'born_in_chaos_v1:lord_pumpkinhead': 1,
    'born_in_chaos_v1:lord_pumpkinhead_withouta_horse': 1,
    'born_in_chaos_v1:sir_pumpkinhead': 1,
    'born_in_chaos_v1:missioner': 1,
    'born_in_chaos_v1:nightmare_stalker': 1,
};

const CS2_ROLL_TICKS = [0, 2, 4, 6, 8, 10, 13, 16, 20, 25, 31, 38];
const ACTIVE_CS2_ROLLS = {};
const PENDING_CS2_MENU_OPENS = [];

function cs2GunKey(gunId) {
    return 'cs2_k_' + String(gunId).replace(/[^a-z0-9_]/g, '_');
}

function cs2PlaySound(server, playerName, soundId, volume, pitch) {
    server.runCommandSilent(
        'execute as ' + playerName + ' at @s run playsound ' + soundId + ' player @s ~ ~ ~ ' + volume + ' ' + pitch
    );
}

function cs2PlayParticles(server, playerName, particleId, dx, dy, dz, speed, count) {
    server.runCommandSilent(
        'execute as ' + playerName + ' at @s run particle ' + particleId + ' ~ ~1 ~ ' + dx + ' ' + dy + ' ' + dz + ' ' + speed + ' ' + count
    );
}

function cs2FindPlayerByUuid(server, uuidStr) {
    let found = null;
    server.players.forEach((p) => {
        if (String(p.uuid) === uuidStr) found = p;
    });
    return found;
}

function cs2Text(str) {
    return Text.of(String(str)).italic(false);
}

function cs2ApplyText(stack, title, loreLines) {
    let out = stack.withCustomName(cs2Text(title));
    if (loreLines && loreLines.length > 0) {
        const compLore = [];
        for (let i = 0; i < loreLines.length; i++) {
            compLore.push(cs2Text(loreLines[i]));
        }
        out = out.withLore(compLore);
    }
    return out;
}

function cs2MakeIcon(itemId, title, loreLines) {
    return cs2ApplyText(Item.of(itemId), title, loreLines);
}

function cs2MakeGunIcon(gunId, title, loreLines) {
    const stack = Item.of('tacz:modern_kinetic_gun');
    const tag = new $CS2CompoundTag();
    tag.putString('GunId', String(gunId));
    stack.set($CS2DataComponents.CUSTOM_DATA, $CS2CustomData.of(tag));
    return cs2ApplyText(stack, title, loreLines);
}

function cs2ProgressBar(current, target, width) {
    const w = width || 10;
    const ratio = target > 0 ? Math.min(1, Math.max(0, current / target)) : 1;
    const filled = Math.round(ratio * w);
    let bar = '§8[§a';
    for (let i = 0; i < w; i++) {
        if (i === filled) bar += '§7';
        bar += i < filled ? '█' : '░';
    }
    bar += '§8]';
    return bar;
}

function cs2RarityLabel(rarity) {
    if (rarity === 'legendary') return '§c★ ТАЙНОЕ ★';
    if (rarity === 'epic') return '§dЗасекреченное (Epic)';
    return '§9Запрещённое (Rare)';
}

function cs2RarityColor(rarity) {
    if (rarity === 'legendary') return '§c';
    if (rarity === 'epic') return '§d';
    return '§9';
}

function cs2CollectStats(player) {
    const data = player.persistentData;
    let sumPerGunKills = 0;
    let farmedGunsCount = 0;
    const guns = [];

    for (let i = 0; i < CS2_GUNS_META.length; i++) {
        const meta = CS2_GUNS_META[i];
        const kills = data.getInt(cs2GunKey(meta.gunId));
        sumPerGunKills += kills;
        if (kills > 0) farmedGunsCount += 1;

        let ownedOnGun = 0;
        let hasLockedKillSkin = false;
        const killStates = [];
        for (let j = 0; j < meta.killSkins.length; j++) {
            const ks = meta.killSkins[j];
            const owned = $CS2SkinAttachment.hasSkin(player, ks.id);
            if (owned) ownedOnGun += 1;
            else hasLockedKillSkin = true;
            killStates.push({ skin: ks, owned: owned });
        }

        const caseStates = [];
        for (let j = 0; j < meta.caseSkins.length; j++) {
            const cs = meta.caseSkins[j];
            const owned = $CS2SkinAttachment.hasSkin(player, cs.id);
            if (owned) ownedOnGun += 1;
            caseStates.push({ skin: cs, owned: owned });
        }

        guns.push({
            gunId: meta.gunId,
            displayName: meta.displayName,
            kills: kills,
            ownedOnGun: ownedOnGun,
            totalOnGun: meta.killSkins.length + meta.caseSkins.length,
            hasLockedKillSkin: hasLockedKillSkin,
            killStates: killStates,
            caseStates: caseStates,
        });
    }

    let unlockedTotal = 0;
    let unlockedCovert = 0;
    let unlockedEpic = 0;
    let unlockedRare = 0;
    const unlockedSkins = [];

    for (let i = 0; i < CS2_ALL_SKINS.length; i++) {
        const s = CS2_ALL_SKINS[i];
        if ($CS2SkinAttachment.hasSkin(player, s.id)) {
            unlockedTotal += 1;
            if (s.rarity === 'legendary') unlockedCovert += 1;
            else if (s.rarity === 'epic') unlockedEpic += 1;
            else unlockedRare += 1;
            unlockedSkins.push(s);
        }
    }

    const totalGunKills = Math.max(data.getInt('cs2_total_gun_kills'), sumPerGunKills);
    return {
        guns: guns,
        unlockedSkins: unlockedSkins,
        unlockedTotal: unlockedTotal,
        unlockedCovert: unlockedCovert,
        unlockedEpic: unlockedEpic,
        unlockedRare: unlockedRare,
        totalGunKills: totalGunKills,
        totalHeadshots: data.getInt('cs2_total_headshots'),
        casesOpened: data.getInt('cs2_cases_opened'),
        casesFromBosses: data.getInt('cs2_cases_from_bosses'),
        casesFromMobs: data.getInt('cs2_cases_from_mobs'),
        farmedGunsCount: farmedGunsCount,
    };
}

function cs2QueueMenu(player, tab, page, filter, playClick) {
    if (!player) return;
    if (playClick && player.server) {
        cs2PlaySound(player.server, player.username, 'minecraft:ui.button.click', 0.5, 1.1);
    }
    PENDING_CS2_MENU_OPENS.push({
        uuid: String(player.uuid),
        tab: tab || 'weapons',
        page: page || 0,
        filter: filter || 'all',
    });
}

function openCS2Menu(player, tab, page, filter) {
    if (!player) return;
    const activeTab = tab === 'skins' || tab === 'overview' ? tab : 'weapons';
    const activeFilter = filter || 'all';
    const stats = cs2CollectStats(player);

    const perPage = 36;
    let listItems = [];
    let totalPages = 1;
    let safePage = Math.max(0, page || 0);

    if (activeTab === 'weapons') {
        listItems = stats.guns.filter((g) => {
            if (activeFilter === 'farmed') return g.kills > 0;
            if (activeFilter === 'pending') return g.hasLockedKillSkin;
            return true;
        });
        listItems.sort((a, b) => {
            if (a.kills !== b.kills) return b.kills - a.kills;
            if (a.hasLockedKillSkin !== b.hasLockedKillSkin) return a.hasLockedKillSkin ? -1 : 1;
            return a.displayName.toLowerCase().localeCompare(b.displayName.toLowerCase());
        });
        totalPages = Math.max(1, Math.ceil(listItems.length / perPage));
        if (safePage >= totalPages) safePage = totalPages - 1;
    } else if (activeTab === 'skins') {
        const rarRank = { legendary: 0, epic: 1, rare: 2 };
        listItems = stats.unlockedSkins.filter((s) => {
            if (activeFilter === 'covert') return s.rarity === 'legendary';
            if (activeFilter === 'kills') return s.rarity !== 'legendary';
            return true;
        });
        listItems.sort((a, b) => {
            const ra = rarRank[a.rarity] !== undefined ? rarRank[a.rarity] : 3;
            const rb = rarRank[b.rarity] !== undefined ? rarRank[b.rarity] : 3;
            if (ra !== rb) return ra - rb;
            return a.name.toLowerCase().localeCompare(b.name.toLowerCase());
        });
        totalPages = Math.max(1, Math.ceil(listItems.length / perPage));
        if (safePage >= totalPages) safePage = totalPages - 1;
    }

    let title = '§8CS2 • Прогресс пушек';
    if (activeTab === 'skins') title = '§8CS2 • Выбитые скины (' + stats.unlockedTotal + '/' + CS2_ALL_SKINS.length + ')';
    else if (activeTab === 'overview') title = '§8CS2 • Общая статистика';

    player.openChestGUI(cs2Text(title), 6, (gui) => {
        gui.playerSlots = false;
        gui.anyClicked = (e) => {
            e.setHandled();
        };

        const glass = cs2MakeIcon('minecraft:gray_stained_glass_pane', ' ', []);
        const lightGlass = cs2MakeIcon('minecraft:light_gray_stained_glass_pane', '§8— Свободный слот топа —', [
            '§7Убивайте мобов из разных пушек,',
            '§7чтобы попасть в топ-5.',
        ]);

        // Fill top & bottom bars
        for (let x = 0; x < 9; x++) {
            gui.getSlot(x, 0).setItem(glass);
            gui.getSlot(x, 5).setItem(glass);
        }

        // Top Navigation Tabs
        const wSlot = gui.getSlot(0, 0);
        wSlot.setItem(
            cs2MakeGunIcon(
                'tacz:ak47',
                (activeTab === 'weapons' ? '§a§l▸ ' : '§f') + 'Прогресс пушек (киллы)',
                [
                    '§7Убийства с каждой пушки и',
                    '§7прогресс до Rare / Epic скинов.',
                    '§7Прокачано пушек: §f' + stats.farmedGunsCount + '/' + CS2_GUNS_META.length,
                    activeTab === 'weapons' ? '§a✔ Открыто сейчас' : '§eНажмите, чтобы открыть',
                ]
            )
        );
        wSlot.setLeftClicked((e) => {
            e.setHandled();
            cs2QueueMenu(player, 'weapons', 0, 'all', true);
        });

        const sSlot = gui.getSlot(1, 0);
        sSlot.setItem(
            cs2MakeIcon(
                'kubejs:cs2_case',
                (activeTab === 'skins' ? '§a§l▸ ' : '§f') + 'Выбитые скины (' + stats.unlockedTotal + '/' + CS2_ALL_SKINS.length + ')',
                [
                    '§7Список всех открытых скинов CS2.',
                    '§c★ Тайное: §f' + stats.unlockedCovert + '/' + CS2_CASE_SKINS.length,
                    '§dEpic: §f' + stats.unlockedEpic + '/54 §8| §9Rare: §f' + stats.unlockedRare + '/36',
                    activeTab === 'skins' ? '§a✔ Открыто сейчас' : '§eНажмите, чтобы открыть',
                ]
            )
        );
        sSlot.setLeftClicked((e) => {
            e.setHandled();
            cs2QueueMenu(player, 'skins', 0, 'all', true);
        });

        const oSlot = gui.getSlot(2, 0);
        oSlot.setItem(
            cs2MakeIcon(
                'minecraft:writable_book',
                (activeTab === 'overview' ? '§a§l▸ ' : '§f') + 'Общая статистика',
                [
                    '§7Сводка фарма: убийства, хэдшоты,',
                    '§7кейсы с боссов и мобов, топ-5 пушек.',
                    activeTab === 'overview' ? '§a✔ Открыто сейчас' : '§eНажмите, чтобы открыть',
                ]
            )
        );
        oSlot.setLeftClicked((e) => {
            e.setHandled();
            cs2QueueMenu(player, 'overview', 0, 'all', true);
        });

        // Context Filter Button (slot 4, 0)
        if (activeTab === 'weapons') {
            const labels = {
                all: 'Все пушки (' + CS2_GUNS_META.length + ')',
                farmed: 'С киллами (>0)',
                pending: 'Недофармленные',
            };
            const nextMap = { all: 'farmed', farmed: 'pending', pending: 'all' };
            const fSlot = gui.getSlot(4, 0);
            fSlot.setItem(
                cs2MakeIcon('minecraft:hopper', '§6Фильтр: §f' + (labels[activeFilter] || labels.all), [
                    (activeFilter === 'all' ? '§a▸ ' : '§7  ') + 'Все пушки (' + CS2_GUNS_META.length + ')',
                    (activeFilter === 'farmed' ? '§a▸ ' : '§7  ') + 'С киллами (>0)',
                    (activeFilter === 'pending' ? '§a▸ ' : '§7  ') + 'Недофармленные',
                    '§eНажмите, чтобы сменить фильтр',
                ])
            );
            fSlot.setLeftClicked((e) => {
                e.setHandled();
                cs2QueueMenu(player, 'weapons', 0, nextMap[activeFilter] || 'all', true);
            });
        } else if (activeTab === 'skins') {
            const labels = {
                all: 'Все выбитые',
                covert: 'Только ★ Тайное',
                kills: 'Только Rare/Epic',
            };
            const nextMap = { all: 'covert', covert: 'kills', kills: 'all' };
            const fSlot = gui.getSlot(4, 0);
            fSlot.setItem(
                cs2MakeIcon('minecraft:hopper', '§6Фильтр: §f' + (labels[activeFilter] || labels.all), [
                    (activeFilter === 'all' ? '§a▸ ' : '§7  ') + 'Все выбитые',
                    (activeFilter === 'covert' ? '§a▸ ' : '§7  ') + 'Только ★ Тайное',
                    (activeFilter === 'kills' ? '§a▸ ' : '§7  ') + 'Только Rare/Epic',
                    '§eНажмите, чтобы сменить фильтр',
                ])
            );
            fSlot.setLeftClicked((e) => {
                e.setHandled();
                cs2QueueMenu(player, 'skins', 0, nextMap[activeFilter] || 'all', true);
            });
        }

        // Summary Badge (slot 6, 0)
        const pct = Math.round((stats.unlockedTotal / CS2_ALL_SKINS.length) * 100);
        gui.getSlot(6, 0).setItem(
            cs2MakeIcon('minecraft:nether_star', '§6Сводка CS2', [
                '§7Убийств из оружия: §f' + stats.totalGunKills,
                '§7Открыто скинов: §a' + stats.unlockedTotal + '§7/' + CS2_ALL_SKINS.length + ' §8(' + pct + '%)',
                '§7Открыто кейсов: §d' + stats.casesOpened,
            ])
        );

        // Close Button (slot 8, 0)
        const closeSlot = gui.getSlot(8, 0);
        closeSlot.setItem(cs2MakeIcon('minecraft:barrier', '§c✖ Закрыть', ['§7Закрыть меню CS2']));
        closeSlot.setLeftClicked((e) => {
            e.setHandled();
            player.closeContainer();
        });

        // Main Content Area (rows 1..4)
        if (activeTab === 'weapons') {
            if (listItems.length === 0) {
                gui.getSlot(4, 2).setItem(
                    cs2MakeIcon('minecraft:barrier', '§eНет пушек по фильтру', [
                        '§7Попробуйте переключить фильтр',
                        '§7в верхней панели или сделайте',
                        '§7первый килл из оружия!',
                    ])
                );
            } else {
                const start = safePage * perPage;
                const end = Math.min(listItems.length, start + perPage);
                for (let idx = start; idx < end; idx++) {
                    const g = listItems[idx];
                    const localIdx = idx - start;
                    const gx = localIdx % 9;
                    const gy = 1 + Math.floor(localIdx / 9);

                    const nameColor = g.kills > 0 ? '§a' : '§f';
                    const lore = [
                        '§7Убийств из этой пушки: §f' + g.kills,
                        '§7Скинов открыто: §e' + g.ownedOnGun + '/' + g.totalOnGun,
                    ];

                    if (g.killStates.length > 0) {
                        lore.push('§8— За киллы —');
                        for (let j = 0; j < g.killStates.length; j++) {
                            const st = g.killStates[j];
                            if (st.owned) {
                                lore.push('§a✔ ' + st.skin.name + ' §7(' + st.skin.kills + ' киллов)');
                            } else {
                                const clamped = Math.min(g.kills, st.skin.kills);
                                lore.push(
                                    '§e▸ ' + st.skin.name + ' §f' + clamped + '/' + st.skin.kills
                                );
                                lore.push('  ' + cs2ProgressBar(clamped, st.skin.kills, 12));
                            }
                        }
                    }

                    if (g.caseStates.length > 0) {
                        lore.push('§8— Из кейса CS2 —');
                        for (let j = 0; j < g.caseStates.length; j++) {
                            const st = g.caseStates[j];
                            if (st.owned) {
                                lore.push('§c★ ' + st.skin.name + ' §a✔ Выбит');
                            } else {
                                lore.push('§c★ ' + st.skin.name + ' §8✖ Из кейса CS2');
                            }
                        }
                    }

                    gui.getSlot(gx, gy).setItem(
                        cs2MakeGunIcon(g.gunId, nameColor + g.displayName, lore)
                    );
                }
            }
        } else if (activeTab === 'skins') {
            if (listItems.length === 0) {
                gui.getSlot(4, 2).setItem(
                    cs2MakeIcon('minecraft:barrier', '§eСкины ещё не выбиты', [
                        '§7Открывайте §dКейсы Exodus CS2 §7или',
                        '§7делайте киллы с оружия (50/100),',
                        '§7чтобы пополнить коллекцию.',
                    ])
                );
            } else {
                const start = safePage * perPage;
                const end = Math.min(listItems.length, start + perPage);
                for (let idx = start; idx < end; idx++) {
                    const s = listItems[idx];
                    const localIdx = idx - start;
                    const gx = localIdx % 9;
                    const gy = 1 + Math.floor(localIdx / 9);
                    const source =
                        s.rarity === 'legendary' ? '§dКейс Exodus CS2' : '§bУбийства с оружия';
                    gui.getSlot(gx, gy).setItem(
                        cs2MakeGunIcon(s.gun, cs2RarityColor(s.rarity) + s.name, [
                            '§7Редкость: ' + cs2RarityLabel(s.rarity),
                            '§7Источник: ' + source,
                            '§a✔ Открыт в коллекции',
                        ])
                    );
                }
            }
        } else {
            // Overview Tab
            gui.getSlot(1, 1).setItem(
                cs2MakeIcon('minecraft:netherite_sword', '§6Боевая статистика оружия', [
                    '§7Всего убийств из оружия: §f' + stats.totalGunKills,
                    '§7В голову (хэдшоты): §e' + stats.totalHeadshots,
                    '§7Прокачано пушек (>0): §a' + stats.farmedGunsCount + '§7/' + CS2_GUNS_META.length,
                ])
            );

            gui.getSlot(4, 1).setItem(
                cs2MakeIcon('kubejs:cs2_case', '§dСтатистика кейсов CS2', [
                    '§7Открыто кейсов: §f' + stats.casesOpened,
                    '§7Выбито с боссов: §e' + stats.casesFromBosses,
                    '§7Выбито с мобов (1.5%): §b' + stats.casesFromMobs,
                    '§8(считается с момента добавления меню)',
                ])
            );

            gui.getSlot(7, 1).setItem(
                cs2MakeIcon('minecraft:nether_star', '§aКоллекция CS2: §f' + stats.unlockedTotal + '/' + CS2_ALL_SKINS.length + ' §8(' + pct + '%)', [
                    '§c★ Тайное: §f' + stats.unlockedCovert + '/' + CS2_CASE_SKINS.length,
                    '  ' + cs2ProgressBar(stats.unlockedCovert, CS2_CASE_SKINS.length, 12),
                    '§dЗасекреченное (Epic): §f' + stats.unlockedEpic + '/54',
                    '  ' + cs2ProgressBar(stats.unlockedEpic, 54, 12),
                    '§9Запрещённое (Rare): §f' + stats.unlockedRare + '/36',
                    '  ' + cs2ProgressBar(stats.unlockedRare, 36, 12),
                ])
            );

            gui.getSlot(4, 2).setItem(
                cs2MakeIcon('minecraft:golden_helmet', '§eТоп-5 пушек по убийствам', [
                    '§7Ваши самые результативные стволы',
                    '§7по количеству фрагов.',
                ])
            );

            const topGuns = stats.guns
                .filter((g) => g.kills > 0)
                .sort((a, b) => b.kills - a.kills)
                .slice(0, 5);

            for (let t = 0; t < 5; t++) {
                const tx = 2 + t;
                if (t < topGuns.length) {
                    const tg = topGuns[t];
                    gui.getSlot(tx, 3).setItem(
                        cs2MakeGunIcon(tg.gunId, '§6#' + (t + 1) + ' §f' + tg.displayName, [
                            '§7Убийств: §a' + tg.kills,
                            '§7Скинов открыто: §e' + tg.ownedOnGun + '/' + tg.totalOnGun,
                        ])
                    );
                } else {
                    gui.getSlot(tx, 3).setItem(lightGlass);
                }
            }
        }

        // Bottom Pagination Controls
        if (activeTab !== 'overview') {
            if (safePage > 0) {
                const prevSlot = gui.getSlot(2, 5);
                prevSlot.setItem(
                    cs2MakeIcon('minecraft:arrow', '§e◀ Назад', ['§7Перейти на стр. ' + safePage])
                );
                prevSlot.setLeftClicked((e) => {
                    e.setHandled();
                    cs2QueueMenu(player, activeTab, safePage - 1, activeFilter, true);
                });
            }

            gui.getSlot(4, 5).setItem(
                cs2MakeIcon('minecraft:paper', '§fСтраница ' + (safePage + 1) + ' / ' + totalPages, [
                    '§7Всего записей: §f' + listItems.length,
                ])
            );

            if (safePage + 1 < totalPages) {
                const nextSlot = gui.getSlot(6, 5);
                nextSlot.setItem(
                    cs2MakeIcon('minecraft:arrow', '§eВперёд ▶', ['§7Перейти на стр. ' + (safePage + 2)])
                );
                nextSlot.setLeftClicked((e) => {
                    e.setHandled();
                    cs2QueueMenu(player, activeTab, safePage + 1, activeFilter, true);
                });
            }
        }
    });
}

// Register /cs2 and /cs2stats commands
ServerEvents.commandRegistry((event) => {
    const Commands = event.commands;

    event.register(
        Commands.literal('cs2')
            .executes((ctx) => {
                const player = ctx.source.player;
                if (!player) return 0;
                openCS2Menu(player, 'weapons', 0, 'all');
                return 1;
            })
            .then(
                Commands.literal('skins').executes((ctx) => {
                    const player = ctx.source.player;
                    if (!player) return 0;
                    openCS2Menu(player, 'skins', 0, 'all');
                    return 1;
                })
            )
            .then(
                Commands.literal('overview').executes((ctx) => {
                    const player = ctx.source.player;
                    if (!player) return 0;
                    openCS2Menu(player, 'overview', 0, 'all');
                    return 1;
                })
            )
            .then(
                Commands.literal('stats').executes((ctx) => {
                    const player = ctx.source.player;
                    if (!player) return 0;
                    openCS2Menu(player, 'overview', 0, 'all');
                    return 1;
                })
            )
    );

    event.register(
        Commands.literal('cs2stats').executes((ctx) => {
            const player = ctx.source.player;
            if (!player) return 0;
            openCS2Menu(player, 'weapons', 0, 'all');
            return 1;
        })
    );
});

// 1) Per-player TaCZ / Suffuse gun kill tracker + 1.5% rare case drop
NativeEvents.onEvent($CS2EventPriority.LOWEST, $CS2EntityKillByGunEvent, (event) => {
    if (!event.getLogicalSide().isServer()) return;

    const attacker = event.getAttacker();
    const killed = event.getKilledEntity();
    if (!attacker || !killed) return;
    if (!attacker.isPlayer || !attacker.isPlayer()) return;
    if (killed.isPlayer && killed.isPlayer()) return;

    const isHostile = killed instanceof $CS2Enemy;
    const isSturdy = killed.maxHealth >= 10;
    if (!isHostile && !isSturdy) return;

    const server = attacker.server;
    const gunId = String(event.getGunId());
    const dataKey = cs2GunKey(gunId);
    const data = attacker.persistentData;
    const kills = data.getInt(dataKey) + 1;
    data.putInt(dataKey, kills);
    data.putInt('cs2_total_gun_kills', data.getInt('cs2_total_gun_kills') + 1);
    if (event.isHeadShot && event.isHeadShot()) {
        data.putInt('cs2_total_headshots', data.getInt('cs2_total_headshots') + 1);
    }

    const tiers = CS2_KILL_SKINS[gunId];
    if (tiers && tiers.length > 0) {
        let unlockedAny = false;
        for (let i = 0; i < tiers.length; i++) {
            const tier = tiers[i];
            if (kills >= tier.kills && !$CS2SkinAttachment.hasSkin(attacker, tier.id)) {
                $CS2SkinAttachment.unlockSkin(attacker, tier.id, $CS2UnlockSource.API);
                unlockedAny = true;
                if (server) {
                    cs2PlaySound(server, attacker.username, 'minecraft:ui.toast.challenge_complete', 0.9, 1.0);
                    cs2PlayParticles(server, attacker.username, 'minecraft:totem_of_undying', 0.35, 0.5, 0.35, 0.2, 20);
                }
                attacker.tell(
                    '§6★ [CS2 Скин] §aОткрыт скин §e' + tier.name + ' §7(за ' + kills + ' убийств из этого оружия)!'
                );
            }
        }

        if (!unlockedAny) {
            let nextTier = null;
            for (let i = 0; i < tiers.length; i++) {
                if (!$CS2SkinAttachment.hasSkin(attacker, tiers[i].id)) {
                    nextTier = tiers[i];
                    break;
                }
            }
            if (nextTier && (kills === 1 || kills % 10 === 0)) {
                attacker.displayClientMessage(
                    Text.of('§7[CS2] §f' + kills + '/' + nextTier.kills + ' §7убийств до скина §b' + nextTier.name),
                    true
                );
            }
        }
    }

    if (isHostile && Math.random() < 0.015) {
        data.putInt('cs2_cases_from_mobs', data.getInt('cs2_cases_from_mobs') + 1);
        attacker.give(Item.of('kubejs:cs2_case', 1));
        if (server) {
            cs2PlaySound(server, attacker.username, 'minecraft:entity.experience_orb.pickup', 0.9, 1.3);
        }
        attacker.tell('§6★ [CS2] §aВам выпал §dКейс Exodus CS2 §aза убийство из оружия!');
    }
});

// 2) Boss kill case drops
EntityEvents.death((event) => {
    const entity = event.entity;
    if (!entity) return;
    const entityType = String(entity.type);
    const dropCount = CS2_BOSS_DROPS[entityType];
    if (!dropCount) return;

    let killer = null;
    if (event.source && event.source.player) {
        killer = event.source.player;
    } else if (entity.killCredit && entity.killCredit.isPlayer && entity.killCredit.isPlayer()) {
        killer = entity.killCredit;
    }
    if (!killer) return;

    const kdata = killer.persistentData;
    kdata.putInt('cs2_cases_from_bosses', kdata.getInt('cs2_cases_from_bosses') + dropCount);
    killer.give(Item.of('kubejs:cs2_case', dropCount));
    const server = killer.server;
    if (server) {
        cs2PlaySound(server, killer.username, 'minecraft:entity.player.levelup', 0.9, 1.0);
    }
    killer.tell('§6★ [CS2] §fЗа победу над боссом получено: §d' + dropCount + '× Кейс Exodus CS2§f!');
});

// 3) Animated CS2 Case Opening Roulette (Covert pool unchanged)
ItemEvents.rightClicked('kubejs:cs2_case', (event) => {
    const player = event.player;
    const server = event.server;
    if (!player || !server) return;
    if (player.cooldowns.isOnCooldown(event.item.item)) return;

    const uuid = String(player.uuid);
    if (ACTIVE_CS2_ROLLS[uuid]) {
        player.displayClientMessage(Text.of('§eКейс уже открывается...'), true);
        event.cancel();
        return;
    }

    let pool = CS2_CASE_SKINS.filter((s) => !$CS2SkinAttachment.hasSkin(player, s.id));
    if (pool.length === 0) {
        pool = CS2_ALL_SKINS.filter((s) => !$CS2SkinAttachment.hasSkin(player, s.id));
    }

    if (pool.length === 0) {
        if (!player.isCreative()) {
            event.item.shrink(1);
        }
        player.persistentData.putInt('cs2_cases_opened', player.persistentData.getInt('cs2_cases_opened') + 1);
        player.giveExperiencePoints(1000);
        player.give(Item.of('kubejs:coin_mythic', 1));
        cs2PlaySound(server, player.username, 'minecraft:entity.player.levelup', 1.0, 1.2);
        player.tell('§6★ [CS2] §aВсе 179 скинов уже открыты! Компенсация: §e1000 XP §aи §cМифическая монета.');
        player.addItemCooldown('kubejs:cs2_case', 20);
        event.cancel();
        return;
    }

    if (!player.isCreative()) {
        event.item.shrink(1);
    }
    player.persistentData.putInt('cs2_cases_opened', player.persistentData.getInt('cs2_cases_opened') + 1);
    player.addItemCooldown('kubejs:cs2_case', 45);

    const winner = pool[Math.floor(Math.random() * pool.length)];
    ACTIVE_CS2_ROLLS[uuid] = {
        playerName: player.username,
        uuid: uuid,
        winner: winner,
        ticks: 0,
        isCovert: winner.rarity === 'legendary',
    };
    event.cancel();
});

ServerEvents.tick((event) => {
    const server = event.server;

    // Drain queued next-tick GUI opens
    if (PENDING_CS2_MENU_OPENS.length > 0) {
        const batch = PENDING_CS2_MENU_OPENS.splice(0, PENDING_CS2_MENU_OPENS.length);
        for (let i = 0; i < batch.length; i++) {
            const req = batch[i];
            const p = cs2FindPlayerByUuid(server, req.uuid);
            if (p) {
                openCS2Menu(p, req.tab, req.page, req.filter);
            }
        }
    }

    const keys = Object.keys(ACTIVE_CS2_ROLLS);
    if (keys.length === 0) return;

    for (let k = 0; k < keys.length; k++) {
        const uuid = keys[k];
        const roll = ACTIVE_CS2_ROLLS[uuid];
        if (!roll) continue;

        const player = cs2FindPlayerByUuid(server, uuid);
        if (!player) {
            delete ACTIVE_CS2_ROLLS[uuid];
            continue;
        }

        const stepIndex = CS2_ROLL_TICKS.indexOf(roll.ticks);
        if (stepIndex !== -1) {
            const sample = CS2_CASE_SKINS[Math.floor(Math.random() * CS2_CASE_SKINS.length)];
            const pitch = (0.9 + (stepIndex / (CS2_ROLL_TICKS.length - 1)) * 0.7).toFixed(2);
            player.displayClientMessage(
                Text.of('§8[§c★§8] §7◀ §f' + sample.name + ' §7▶'),
                true
            );
            cs2PlaySound(server, roll.playerName, 'minecraft:block.note_block.hat', 0.75, pitch);
        }

        if (roll.ticks >= 44) {
            const winner = roll.winner;
            $CS2SkinAttachment.unlockSkin(player, winner.id, $CS2UnlockSource.API);

            const prefix = roll.isCovert ? '§c★ ТАЙНОЕ ★ §f' : '§d★ СКИН ★ §f';
            player.displayClientMessage(Text.of(prefix + winner.name), true);
            cs2PlaySound(server, roll.playerName, 'minecraft:ui.toast.challenge_complete', 1.0, 1.0);
            cs2PlayParticles(server, roll.playerName, 'minecraft:totem_of_undying', 0.4, 0.6, 0.4, 0.25, 35);

            const label = roll.isCovert ? '§c§lТАЙНОЕ§f' : '§d§lСКИН§f';
            server.tell(
                '§c★ [Кейс CS2] §e' + roll.playerName + ' §fвыбил(а) ' + label + ': §6' + winner.name + '§f!'
            );
            delete ACTIVE_CS2_ROLLS[uuid];
            continue;
        }

        roll.ticks += 1;
    }
});

PlayerEvents.loggedOut((event) => {
    const player = event.player;
    if (!player) return;
    const uuid = String(player.uuid);
    const roll = ACTIVE_CS2_ROLLS[uuid];
    if (!roll) return;

    $CS2SkinAttachment.unlockSkin(player, roll.winner.id, $CS2UnlockSource.API);
    delete ACTIVE_CS2_ROLLS[uuid];
});
