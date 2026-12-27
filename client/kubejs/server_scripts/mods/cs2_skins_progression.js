// -----------------------------------------
// Exodus CS2 Skins Progression System
// Combo: Gun-Kill Unlocks (90 rare/epic skins) + Animated CS2 Case (89 Covert skins)
// -----------------------------------------

const $CS2EventPriority = Java.loadClass('net.neoforged.bus.api.EventPriority');
const $CS2EntityKillByGunEvent = Java.loadClass('com.tacz.guns.api.event.common.EntityKillByGunEvent');
const $CS2SkinAttachment = Java.loadClass('org.minechestplate.mcpskins.skin.SkinAttachment');
const $CS2UnlockSource = Java.loadClass('org.minechestplate.mcpskins.api.UnlockSource');
const $CS2Enemy = Java.loadClass('net.minecraft.world.entity.monster.Enemy');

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
    const dataKey = 'cs2_k_' + gunId.replace(/[^a-z0-9_]/g, '_');
    const data = attacker.persistentData;
    const kills = data.getInt(dataKey) + 1;
    data.putInt(dataKey, kills);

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

    killer.give(Item.of('kubejs:cs2_case', dropCount));
    const server = killer.server;
    if (server) {
        cs2PlaySound(server, killer.username, 'minecraft:entity.player.levelup', 0.9, 1.0);
    }
    killer.tell('§6★ [CS2] §fЗа победу над боссом получено: §d' + dropCount + '× Кейс Exodus CS2§f!');
});

// 3) Animated CS2 Case Opening Roulette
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
