import com.exodus.sigame.SiGamePack;
import com.exodus.sigame.SiGamePackLoader;
import com.exodus.sigame.SiGameRewardConfig;
import com.exodus.sigame.SiGameSession;
import com.exodus.sigame.VoiceChatBridge;
import com.exodus.sigame.client.SiGameAudioPlayer;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public final class SiGameVerifyTest {
    private static int passed = 0;
    private static int failed = 0;

    private static void check(boolean cond, String name) {
        if (cond) {
            passed++;
            System.out.println("  [PASS] " + name);
        } else {
            failed++;
            System.err.println("  [FAIL] " + name);
        }
    }

    public static void main(String[] args) throws Exception {
        System.out.println("=== Exodus SIGame v2 Verification Suite ===");
        Path tmp = Files.createTempDirectory("exodus_sigame_test_");

        try {
            testWinterPack(tmp);
            testSiqV4AndV5Parsing(tmp);
            testInteractiveSessionAndSecrets();
            testRewardConfig(tmp);
            testAudioDecoding();
            testV21Hardening(tmp);
            testOptimizations(tmp);
            testStabilityAndCompatibility(tmp);
        } finally {
            try (var s = Files.walk(tmp)) {
                s.sorted(java.util.Comparator.reverseOrder()).forEach(p -> {
                    try { Files.deleteIfExists(p); } catch (Throwable ignored) {}
                });
            }
        }

        System.out.println("=== Result: " + passed + " passed, " + failed + " failed ===");
        if (failed > 0) System.exit(1);
    }

    private static void testWinterPack(Path tmp) throws Exception {
        System.out.println("-- Pack: winter_exodus.json --");
        SiGamePackLoader loader = new SiGamePackLoader();
        loader.reload(tmp);
        SiGamePack.Pack p = loader.getFirstPack();
        check(p != null, "default winter_exodus.json extracted & loaded");
        check(p != null && p.rounds().size() >= 2, "winter pack has >=2 rounds");
        check(p != null && p.totalQuestions() >= 10, "winter pack has >=10 questions");
        check(loader.getLastWarnings().isEmpty(), "winter pack loaded with 0 warnings");
        SiGamePack.Question q0 = p.rounds().get(0).themes().get(0).questions().get(0);
        check(q0.options().size() == 4 && q0.correctOption() == 0, "winter pack Q1 has 4 A/B/C/D options with correctOption=0");
    }

    private static void testSiqV4AndV5Parsing(Path tmp) throws Exception {
        System.out.println("-- Pack: synthetic .siq v4 & v5 with PNG + WAV + MP3 + answer media --");
        byte[] png = makeTestPng();
        byte[] wav = makeTestWav(22050, 0.25f);
        byte[] mp3 = makeSilentMp3Frames(4);

        Path siqV4 = tmp.resolve("test_v4.siq");
        String xmlV4 = """
                <?xml version="1.0" encoding="utf-8"?>
                <package name="Test V4 Pack" version="4">
                  <info><authors><author>QA</author></authors></info>
                  <rounds>
                    <round name="Раунд 1">
                      <themes>
                        <theme name="Медиа">
                          <questions>
                            <question price="100">
                              <scenario>
                                <atom type="text">Угадай трек</atom>
                                <atom type="voice">@song.wav</atom>
                                <atom type="image">@q.png</atom>
                                <atom type="marker"/>
                                <atom type="image">@a.png</atom>
                                <atom type="voice">@ans.mp3</atom>
                              </scenario>
                              <right><answer>Тест Ответ</answer></right>
                            </question>
                            <question price="200">
                              <type name="cat"><param name="theme">Кот Тема</param><param name="cost">300</param></type>
                              <scenario><atom type="text">Кот вопрос</atom></scenario>
                              <right><answer>Мяу</answer></right>
                            </question>
                          </questions>
                        </theme>
                      </themes>
                    </round>
                  </rounds>
                </package>
                """;
        writeSiq(siqV4, xmlV4, png, wav, mp3);

        Path siqV5 = tmp.resolve("test_v5.siq");
        String xmlV5 = """
                <?xml version="1.0" encoding="utf-8"?>
                <package name="Test V5 Pack" version="5">
                  <rounds>
                    <round name="Раунд V5">
                      <themes>
                        <theme name="Секреты">
                          <questions>
                            <question price="200" type="secret">
                              <params>
                                <param name="theme">Новая тема</param>
                                <param name="price" type="numberSet"><numberSet minimum="200" maximum="800" step="200"/></param>
                                <param name="question" type="content">
                                  <item type="audio" isRef="True">ans.mp3</item>
                                </param>
                                <param name="answer" type="content">
                                  <item type="image" isRef="True">a.png</item>
                                </param>
                              </params>
                              <right><answer>Ответ V5</answer></right>
                            </question>
                            <question price="300" type="stake">
                              <params>
                                <param name="question" type="content"><item type="text">Аукцион вопрос</item></param>
                                <param name="answerOptions" type="content">
                                  <item type="text">Нет1</item>
                                  <item type="text">Торг</item>
                                  <item type="text">Нет2</item>
                                  <item type="text">Нет3</item>
                                </param>
                              </params>
                              <right><answer>Торг</answer></right>
                            </question>
                          </questions>
                        </theme>
                      </themes>
                    </round>
                    <round name="Финал" type="final">
                      <themes>
                        <theme name="Финал А"><questions><question price="0"><params><param name="question"><item type="text">Ф1</item></param></params><right><answer>А1</answer></right></question></questions></theme>
                        <theme name="Финал Б"><questions><question price="0"><params><param name="question"><item type="text">Ф2</item></param></params><right><answer>А2</answer></right></question></questions></theme>
                      </themes>
                    </round>
                  </rounds>
                </package>
                """;
        writeSiq(siqV5, xmlV5, png, wav, mp3);

        SiGamePackLoader loader = new SiGamePackLoader();
        loader.reload(tmp);

        SiGamePack.Pack p4 = loader.getPack("test_v4");
        check(p4 != null, "siq v4 loaded");
        check(p4 != null && p4.imageCount() == 2, "siq v4 loaded 2 images (q + answer)");
        check(p4 != null && p4.audioCount() == 2, "siq v4 loaded 2 audios (wav + mp3)");
        SiGamePack.Question q4 = p4.rounds().get(0).themes().get(0).questions().get(0);
        check(!q4.imageKey().isBlank() && !q4.answerImageKey().isBlank(), "siq v4 question & post-marker answer images mapped");
        check(!q4.audioKey().isBlank() && !q4.answerAudioKey().isBlank(), "siq v4 question & post-marker answer audios mapped");
        check(loader.getAudioBlob(q4.audioKey()) != null && "wav".equals(loader.getAudioBlob(q4.audioKey()).format()), "wav blob cached");
        check(loader.getAudioBlob(q4.answerAudioKey()) != null && "mp3".equals(loader.getAudioBlob(q4.answerAudioKey()).format()), "mp3 blob cached");

        SiGamePack.Pack p5 = loader.getPack("test_v5");
        check(p5 != null, "siq v5 loaded");
        SiGamePack.Question q5cat = p5.rounds().get(0).themes().get(0).questions().get(0);
        check(q5cat.type() == SiGamePack.QuestionType.CAT_IN_BAG, "siq v5 secret parsed as CAT_IN_BAG");
        check(q5cat.catMinPrice() == 200 && q5cat.catMaxPrice() == 800 && q5cat.catStep() == 200, "siq v5 numberSet parsed (200..800 step 200)");
        check(!q5cat.audioKey().isBlank() && !q5cat.answerImageKey().isBlank(), "siq v5 isRef audio & answer image resolved without @");
        check(q5cat.promptText().contains("аудио"), "siq v5 audio-only question gets fallback prompt");
        SiGamePack.Question q5auc = p5.rounds().get(0).themes().get(0).questions().get(1);
        check(q5auc.type() == SiGamePack.QuestionType.AUCTION, "siq v5 stake parsed as AUCTION");
        check(q5auc.options().size() == 4 && q5auc.correctOption() == 1, "siq v5 answerOptions parsed & matched correctOption=1");
    }

    private static void testInteractiveSessionAndSecrets() {
        System.out.println("-- Session: player turns, Cat, Auction, Audio PAUSE/RESUME, Final secrets & FINAL_REVIEW --");
        SiGamePack.Question qAud = new SiGamePack.Question(100, SiGamePack.QuestionType.NORMAL,
                "Audio?", "Ans1", "", "", "", "", "p:aud:1", "", "p:aud:ans", "", 100, 100, 100, 100,
                List.of("Ans1", "Wrong2", "Wrong3", "Wrong4"), 0);
        SiGamePack.Question qCat = new SiGamePack.Question(200, SiGamePack.QuestionType.CAT_IN_BAG,
                "Cat?", "Meow", "", "", "", "", "", "", "", "CatTheme", 200, 200, 600, 100, List.of(), -1);
        SiGamePack.Question qAuc = new SiGamePack.Question(300, SiGamePack.QuestionType.AUCTION,
                "Auction?", "BidAns", "", "", "", "", "", "", "", "", 300, 300, 300, 100, List.of(), -1);
        SiGamePack.Question qFin1 = new SiGamePack.Question(0, SiGamePack.QuestionType.FINAL,
                "FinalQ1", "FinA1", "", "", "", "", "", "", "", "", 0, 0, 0, 100, List.of(), -1);
        SiGamePack.Question qFin2 = new SiGamePack.Question(0, SiGamePack.QuestionType.FINAL,
                "FinalQ2", "FinA2", "", "", "", "", "", "", "", "", 0, 0, 0, 100, List.of(), -1);

        SiGamePack.Pack pack = new SiGamePack.Pack("qa", "QA Pack", "Test", "", "json", 0, 2, 0, List.of(
                new SiGamePack.Round("R1", false, List.of(new SiGamePack.Theme("T1", List.of(qAud, qCat, qAuc)))),
                new SiGamePack.Round("Final", true, List.of(
                        new SiGamePack.Theme("FT1", List.of(qFin1)),
                        new SiGamePack.Theme("FT2", List.of(qFin2))
                ))
        ));

        SiGameSession sess = new SiGameSession();
        UUID u0 = UUID.randomUUID();
        UUID u1 = UUID.randomUUID();
        sess.setHost(u0, "Host");
        sess.assignPlayer(0, u0, "Alice", false);
        sess.assignPlayer(1, u1, "Bob", false);
        check(sess.startGame(pack), "session started");
        check(sess.getPhase() == SiGameSession.Phase.BOARD, "starts on BOARD");

        long t = 10_000L;
        // Wrong slot cannot pick
        sess.playerPickCell(1, 0, 0, t);
        check(sess.getPhase() == SiGameSession.Phase.BOARD, "non-picker slot rejected on BOARD");

        // Picker (slot 0) picks audio question
        var rPick = sess.playerPickCell(0, 0, 0, t);
        check(sess.getPhase() == SiGameSession.Phase.QUESTION_READING, "picker opened QUESTION_READING");
        check("PLAY".equals(rPick.audioCommand) && "p:aud:1".equals(rPick.audioKey), "audio PLAY emitted on open");

        // Picker picks option [2] (auto-buzzes & pauses audio!)
        sess.toggleBuzzers(t);
        var rBuzz = sess.playerSelectOption(0, 2, t + 100);
        check(sess.getPhase() == SiGameSession.Phase.ANSWER_WAIT, "option select auto-buzzed into ANSWER_WAIT");
        check(sess.getSelectedOptionIdx() == 2, "selectedOption set to 2 (C)");
        check("PAUSE".equals(rBuzz.audioCommand), "audio PAUSE emitted on buzz");
        check(sess.buildPublicStateJson(null).getAsJsonObject("question").get("correctOption").getAsInt() == -1,
                "SECRET SAFETY: correctOption hidden in public JSON during ANSWER_WAIT");
        check(sess.buildHostSecretJson(List.of(pack), List.of(), List.of()).get("correctOption").getAsInt() == 0,
                "host secret JSON exposes correctOption=0");

        // Wrong answer rebounds & resumes audio
        var rWrong = sess.judgeWrong(t + 500);
        check(sess.getPhase() == SiGameSession.Phase.QUESTION_OPEN, "rebound re-opened buzzers");
        check(sess.getSelectedOptionIdx() == -1, "selectedOption cleared on rebound");
        check("RESUME".equals(rWrong.audioCommand), "audio RESUME emitted on rebound");

        // Bob buzzes & answers correctly -> reveal + answer audio + questionsPlayedCount == 1
        sess.onSlotBuzz(1, t + 600);
        var rCor = sess.judgeCorrect(t + 700);
        check(sess.getPhase() == SiGameSession.Phase.ANSWER_REVEAL, "correct enters ANSWER_REVEAL");
        check(sess.buildPublicStateJson(null).getAsJsonObject("question").get("correctOption").getAsInt() == 0,
                "correctOption exposed publicly on ANSWER_REVEAL");
        check("PLAY".equals(rCor.audioCommand) && "p:aud:ans".equals(rCor.audioKey), "answer audio PLAY emitted");
        check(sess.getQuestionsPlayedCount() == 1, "questionsPlayedCount incremented to 1");
        check(sess.getPickerSlot() == 1, "picker moved to Bob");

        // Return to board -> Bob picks Cat-in-Bag
        var rBack = sess.returnToBoardOrNextRound();
        check("STOP".equals(rBack.audioCommand), "audio STOP on return to board");
        sess.playerPickCell(1, 0, 1, t + 1000);
        check(sess.getPhase() == SiGameSession.Phase.CAT_ASSIGN, "entered CAT_ASSIGN");
        // Cannot pass to self when >=2 players
        var rSelf = sess.playerCatPass(1, 1, 500, t + 1100);
        check(sess.getPhase() == SiGameSession.Phase.CAT_ASSIGN && !rSelf.notice.isBlank(), "cat self-pass rejected");
        // Valid pass with clamped price (9999 -> 600)
        sess.playerCatPass(1, 0, 9999, t + 1200);
        check(sess.getPhase() == SiGameSession.Phase.ANSWER_WAIT && sess.getEffectivePrice() == 600, "cat passed & price clamped to 600");
        sess.judgeCorrect(t + 1300); // Alice = -100 + 600 = 500
        sess.returnToBoardOrNextRound();
        check(sess.getSlot(0).score == 500 && sess.getSlot(1).score == 100, "scores right after cat (500, 100)");

        // Auction: clean separate session for multi-player bidding test
        SiGameSession auc = new SiGameSession();
        auc.assignPlayer(0, u0, "Alice", false);
        auc.assignPlayer(1, u1, "Bob", false);
        auc.startGame(pack);
        auc.adjustScore(0, 500);
        auc.adjustScore(1, 700);
        auc.playerPickCell(0, 0, 2, t);
        check(auc.getPhase() == SiGameSession.Phase.AUCTION_BID && auc.getAuctionTurnSlot() == 1, "auction opens on slot 0, turn passes to slot 1");
        auc.playerAuctionBid(1, 400, t + 100);
        check(auc.getAuctionLeaderSlot() == 1 && auc.getAuctionCurrentBid() == 400 && auc.getAuctionTurnSlot() == 0, "bob raised to 400, turn back to alice");
        // Invalid bid (lower than current)
        auc.playerAuctionBid(0, 350, t + 200);
        check(auc.getAuctionCurrentBid() == 400, "invalid low bid rejected");
        auc.playerAuctionPass(0, t + 300);
        check(auc.getPhase() == SiGameSession.Phase.ANSWER_WAIT && auc.getActiveBuzzerSlot() == 1 && auc.getEffectivePrice() == 400, "alice pass ends auction, bob wins at 400");

        // Final round secret safety + FINAL_REVIEW
        sess.switchRound(1);
        check(sess.getPhase() == SiGameSession.Phase.FINAL_THEMES, "entered FINAL_THEMES");
        int elimTurn = sess.getFinalElimTurnSlot();
        check(elimTurn == 1, "lowest positive scorer (Bob=100) eliminates first");
        sess.playerFinalEliminate(1, 0); // eliminate FT1
        check(sess.getFinalElimTurnSlot() == 0, "elim turn rotated to Alice");

        sess.startFinalWagers();
        check(sess.getPhase() == SiGameSession.Phase.FINAL_WAGERS, "entered FINAL_WAGERS");
        sess.playerSetFinalWager(0, 321);
        JsonObject pubW = sess.buildPublicStateJson(null);
        JsonArray pubSlotsW = pubW.getAsJsonArray("slots");
        check(pubSlotsW.get(0).getAsJsonObject().get("wagerReady").getAsBoolean(), "public JSON marks wagerReady=true");
        check(pubSlotsW.get(0).getAsJsonObject().get("wager").getAsInt() == 0, "SECRET SAFETY: public JSON hides wager number!");
        check(!pubW.toString().contains("321"), "SECRET SAFETY: 321 absent from public JSON");
        JsonObject privAlice = sess.buildPlayerPrivateJson(0);
        check(privAlice.get("myWager").getAsInt() == 321, "private JSON exposes Alice's own wager=321");
        JsonObject hostW = sess.buildHostSecretJson(List.of(pack), List.of(), List.of());
        check(hostW.toString().contains("321"), "host secret JSON shows real wager 321");

        sess.playerSetFinalWager(1, 50);
        sess.startFinalQuestion(t + 5000);
        sess.playerSubmitFinalAnswer(0, "СЕКРЕТНЫЙ_ОТВЕТ_АЛИСЫ");
        JsonObject pubQ = sess.buildPublicStateJson(null);
        check(!pubQ.toString().contains("СЕКРЕТНЫЙ_ОТВЕТ_АЛИСЫ"), "SECRET SAFETY: written answer hidden in public JSON");
        check(pubQ.getAsJsonArray("slots").get(0).getAsJsonObject().get("answerSubmitted").getAsBoolean(), "answerSubmitted=true visible publicly");

        sess.startFinalReview();
        check(sess.getPhase() == SiGameSession.Phase.FINAL_REVIEW, "entered FINAL_REVIEW");
        check(!sess.buildPublicStateJson(null).toString().contains("СЕКРЕТНЫЙ_ОТВЕТ_АЛИСЫ"), "answer still hidden until host reveals slot");
        sess.revealFinalSlot(0);
        check(sess.buildPublicStateJson(null).toString().contains("СЕКРЕТНЫЙ_ОТВЕТ_АЛИСЫ"), "revealed answer now visible publicly");
        sess.judgeFinalSlot(0, true);
        check(sess.getSlot(0).score == 500 + 321, "final wager added on correct");
        sess.judgeFinalSlot(1, false);
        check(sess.getSlot(1).score == 100 - 50, "final wager subtracted on wrong");

        sess.openPodium();
        check(sess.getPhase() == SiGameSession.Phase.PODIUM, "entered PODIUM");
    }

    private static void testRewardConfig(Path tmp) throws Exception {
        System.out.println("-- Rewards config: rewards.json --");
        Path dir = tmp.resolve("cfg");
        SiGameRewardConfig cfg = SiGameRewardConfig.loadOrCreate(dir);
        check(Files.exists(dir.resolve("rewards.json")), "rewards.json auto-created");
        check(cfg.enabled && cfg.minQuestionsPlayed == 3 && cfg.playerCooldownMinutes == 60, "default anti-abuse values set");
        check(cfg.tierForPlace(0).cases() == 3 && cfg.tierForPlace(9).cases() == 1, "tier lookup works for 1st & participation");

        String custom = """
                { "enabled": true, "minQuestionsPlayed": 5, "playerCooldownMinutes": 120,
                  "requireNonNegativeScore": true,
                  "places": [{ "cases": 7, "coinKey": "vCoinLegendary", "coins": 4, "coinLabel": "Лег" }] }
                """;
        Files.writeString(dir.resolve("rewards.json"), custom, StandardCharsets.UTF_8);
        SiGameRewardConfig reloaded = SiGameRewardConfig.loadOrCreate(dir);
        check(reloaded.minQuestionsPlayed == 5 && reloaded.playerCooldownMinutes == 120 && reloaded.requireNonNegativeScore, "custom rewards.json reloaded");
        check(reloaded.tierForPlace(0).cases() == 7, "custom 1st place cases loaded");
    }

    private static void testAudioDecoding() throws Exception {
        System.out.println("-- Audio decode: WAV + shaded JLayer MP3 (.ser tables) --");
        byte[] wav = makeTestWav(22050, 0.3f);
        SiGameAudioPlayer.DecodedPcm dWav = SiGameAudioPlayer.decodeForTest("wav", wav);
        check(dWav != null && dWav.pcm().length > 1000 && dWav.sampleRate() == 22050, "WAV decoded to 16-bit PCM");
        check(dWav != null && dWav.eqBars().length >= 4 && dWav.eqBars()[0].length == SiGameAudioPlayer.EQ_BARS, "WAV equalizer slices generated");

        byte[] mp3 = makeSilentMp3Frames(6);
        SiGameAudioPlayer.DecodedPcm dMp3 = SiGameAudioPlayer.decodeForTest("mp3", mp3);
        check(dMp3 != null && dMp3.pcm().length > 0 && dMp3.sampleRate() == 44100, "MP3 decoded via shaded JLayer (.ser tables OK!)");
        check(dMp3 != null && dMp3.eqBars().length > 0 && dMp3.eqBars()[0].length == SiGameAudioPlayer.EQ_BARS, "MP3 equalizer slices generated");
    }

    private static void testV21Hardening(Path tmp) throws Exception {
        System.out.println("-- v2.1: score preservation, NO_RISK, pause/resume, undo cell, .siq +/%20 --");
        // 1. Safe percent decoding preserves '+'
        check("AC+DC Hit.mp3".equals(SiGamePackLoader.decodePercentUtf8("AC+DC%20Hit.mp3")),
                "decodePercentUtf8 keeps literal '+' and decodes %20");

        // 2. Synthetic .siq with '+' and '%20' filenames + type="noRisk"
        byte[] png = makeTestPng();
        byte[] wav = makeTestWav(22050, 0.15f);
        Path specialSiq = tmp.resolve("special_v21.siq");
        String xml = """
                <?xml version="1.0" encoding="utf-8"?>
                <package name="Special V21" version="5">
                  <rounds>
                    <round name="R1">
                      <themes>
                        <theme name="Compat">
                          <questions>
                            <question price="300" type="noRisk">
                              <params>
                                <param name="question" type="content">
                                  <item type="image" isRef="True">2+2%20pic.png</item>
                                  <item type="audio" isRef="True">AC+DC%20Hit.wav</item>
                                </param>
                              </params>
                              <right><answer>OK</answer></right>
                            </question>
                          </questions>
                        </theme>
                      </themes>
                    </round>
                  </rounds>
                </package>
                """;
        try (ZipOutputStream z = new ZipOutputStream(Files.newOutputStream(specialSiq), StandardCharsets.UTF_8)) {
            putEntry(z, "content.xml", xml.getBytes(StandardCharsets.UTF_8));
            putEntry(z, "Images/2+2 pic.png", png);
            putEntry(z, "Audio/AC+DC Hit.wav", wav);
        }
        SiGamePackLoader loader = new SiGamePackLoader();
        loader.reload(tmp);
        SiGamePack.Pack sp = loader.getPack("special_v21");
        check(sp != null, "special_v21.siq loaded");
        SiGamePack.Question sq = sp.rounds().get(0).themes().get(0).questions().get(0);
        check(sq.type() == SiGamePack.QuestionType.NO_RISK, "type=noRisk parsed as NO_RISK");
        check(!sq.imageKey().isBlank() && !sq.audioKey().isBlank(), "image & audio with '+' and '%20' resolved");

        // 3. Score preservation on seat move (never steals bot's score!)
        SiGameSession sess = new SiGameSession();
        UUID uAlice = UUID.randomUUID();
        sess.assignPlayer(0, uAlice, "Alice", false);
        sess.addBot(1, "RichBot");
        sess.setScore(0, 450);
        sess.setScore(1, 900);
        sess.assignPlayer(1, uAlice, "Alice", false); // Alice moves to RichBot's chair!
        check(sess.getSlot(1).score == 450, "seat move keeps Alice's own score (450), never steals bot's 900");
        check(!sess.getSlot(0).isOccupied(), "previous slot cleared after move");
        sess.clearSlot(1);
        sess.assignPlayer(2, uAlice, "Alice", false); // reconnects to slot 2
        check(sess.getSlot(2).score == 450, "reconnecting restores Alice's score (450)");

        // 4. NO_RISK wrong answer does NOT subtract points + Pause freezes timer + Undo returns cell
        sess.startGame(sp);
        sess.setScore(2, 500);
        sess.setPickerSlot(2);
        long t = 50_000L;
        sess.playerPickCell(2, 0, 0, t);
        check(sess.getPhase() == SiGameSession.Phase.QUESTION_READING, "picked NO_RISK cell");
        // Undo returns cell to BOARD and makes it usable again
        sess.undoReturnCellToBoard();
        check(sess.getPhase() == SiGameSession.Phase.BOARD && !sess.isCellUsed(0, 0), "undoReturnCellToBoard restored cell");

        // Re-pick -> open -> pause -> tick far ahead (must NOT expire!) -> resume -> buzz -> wrong (0 penalty!)
        sess.playerPickCell(2, 0, 0, t);
        sess.toggleBuzzers(t);
        var pRes = sess.togglePause(t + 1000L);
        check(sess.isPaused() && "PAUSE".equals(pRes.audioCommand), "togglePause froze timer & paused audio");
        sess.tick(t + 120_000L);
        check(sess.getPhase() == SiGameSession.Phase.QUESTION_OPEN, "timer did NOT expire while paused");
        sess.togglePause(t + 120_000L);
        check(!sess.isPaused(), "togglePause resumed timer");
        sess.onSlotBuzz(2, t + 121_000L);
        sess.judgeWrong(t + 121_500L);
        check(sess.getSlot(2).score == 500, "NO_RISK wrong answer subtracted 0 points");
        check(sess.buildPublicStateJson(null).has("paused"), "public JSON includes paused flag");
    }

    private static void testOptimizations(Path tmp) throws Exception {
        System.out.println("-- Optimization: Lazy Media + LRU + Timer Sync Throttle + Benchmark --");
        Path optDir = tmp.resolve("opt_bench");
        Files.createDirectories(optDir);
        byte[] png = makeTestPng();
        byte[] wav = makeTestWav(22050, 0.2f);
        byte[] mp3 = makeSilentMp3Frames(3);
        String xml = """
                <?xml version="1.0" encoding="utf-8"?>
                <package name="Opt Pack" version="4">
                  <rounds>
                    <round name="Раунд 1">
                      <themes>
                        <theme name="Тема">
                          <questions>
                            <question price="100">
                              <scenario>
                                <atom type="image">@q.png</atom>
                                <atom type="voice">@song.wav</atom>
                                <atom type="marker"/>
                                <atom type="image">@a.png</atom>
                                <atom type="voice">@ans.mp3</atom>
                              </scenario>
                              <right><answer>Да</answer></right>
                            </question>
                          </questions>
                        </theme>
                      </themes>
                    </round>
                  </rounds>
                </package>
                """;
        for (int i = 0; i < 4; i++) {
            writeSiq(optDir.resolve("opt_" + i + ".siq"), xml, png, wav, mp3);
        }

        SiGamePackLoader loader = new SiGamePackLoader();
        long t0 = System.nanoTime();
        loader.reload(optDir);
        double elapsedMs = (System.nanoTime() - t0) / 1_000_000.0;
        System.out.printf("  [INFO] Lazy reload of 5 packs (4 .siq w/ media + default) took %.2f ms%n", elapsedMs);

        check(loader.getCachedImageCount() == 0 && loader.getCachedAudioCount() == 0,
                "lazy reload keeps image & audio caches empty until accessed");
        SiGamePack.Pack p = loader.getPack("opt_0");
        check(p != null && p.imageCount() == 2 && p.audioCount() == 2,
                "lazy reload still counts media stats accurately (2 img, 2 aud)");
        if (p != null) {
            SiGamePack.Question q = p.rounds().get(0).themes().get(0).questions().get(0);
            byte[] img = loader.getImageBytes(q.imageKey());
            check(img != null && img.length > 0 && loader.getCachedImageCount() == 1,
                    "on-demand getImageBytes decodes & caches 1 image");
            SiGamePackLoader.AudioBlob aud = loader.getAudioBlob(q.audioKey());
            check(aud != null && aud.bytes().length > 0 && "wav".equals(aud.format()) && loader.getCachedAudioCount() == 1,
                    "on-demand getAudioBlob reads & caches 1 audio");
        }

        // Timer sync throttle: 1s tick -> no broadcast, >=5s tick -> drift sync, expiry -> immediate ANSWER_REVEAL
        SiGameSession sess = new SiGameSession();
        sess.assignPlayer(0, UUID.randomUUID(), "HostTest", false);
        sess.setPack(p);
        sess.startGame(p);
        long base = 100_000L;
        sess.selectQuestion(0, 0, base);
        sess.toggleBuzzers(base); // starts OPEN_SECONDS (15s) timer
        check(sess.hasActiveTimer(), "hasActiveTimer true after toggleBuzzers");
        var r1 = sess.tick(base + 1_000L);
        check(!r1.stateChanged && sess.getPhase() == SiGameSession.Phase.QUESTION_OPEN,
                "1s timer tick throttled (stateChanged=false)");
        var r5 = sess.tick(base + 5_000L);
        check(r5.stateChanged && sess.getPhase() == SiGameSession.Phase.QUESTION_OPEN,
                "5s timer tick emits drift correction (stateChanged=true)");
        var r6 = sess.tick(base + 6_000L);
        check(!r6.stateChanged, "6s timer tick throttled after 5s drift sync");
        var rEnd = sess.tick(base + 20_000L);
        check(rEnd.stateChanged && sess.getPhase() == SiGameSession.Phase.ANSWER_REVEAL,
                "timer expiry immediately transitions to ANSWER_REVEAL");
        check(!sess.hasActiveTimer(), "hasActiveTimer false after expiry");
    }

    private static void testStabilityAndCompatibility(Path tmp) throws Exception {
        System.out.println("-- Stability & Compatibility: VoiceChat absence, LRU caps, corrupt files, fuzz/stress --");

        // 1. Optional VoiceChat absence safety (must not throw LinkageError/NoClassDefFoundError)
        boolean vcNoThrow = true;
        try {
            check(!VoiceChatBridge.isAvailable(), "VoiceChatBridge.isAvailable() false without server API");
            VoiceChatBridge.syncStudioGroup(true, List.of(UUID.randomUUID()));
            VoiceChatBridge.syncStudioGroup(false, List.of());
        } catch (Throwable t) {
            vcNoThrow = false;
            System.err.println("  VoiceChatBridge threw: " + t);
        }
        check(vcNoThrow, "VoiceChatBridge.syncStudioGroup safe when VoiceChat API absent");

        // 2. LRU eviction cap under load (40 PNGs -> 32 max, 15 WAVs -> 12 max)
        Path lruDir = tmp.resolve("lru_stress");
        Files.createDirectories(lruDir);
        byte[] png = makeTestPng();
        byte[] wav = makeTestWav(11025, 0.05f);
        JsonObject root = new JsonObject();
        root.addProperty("id", "lru_pack");
        root.addProperty("title", "LRU Stress");
        JsonArray rounds = new JsonArray();
        JsonObject r0 = new JsonObject();
        r0.addProperty("name", "R1");
        JsonArray themes = new JsonArray();
        JsonObject t0 = new JsonObject();
        t0.addProperty("name", "Media");
        JsonArray qs = new JsonArray();
        for (int i = 0; i < 40; i++) {
            String imgName = "img_" + i + ".png";
            Files.write(lruDir.resolve(imgName), png);
            JsonObject q = new JsonObject();
            q.addProperty("price", (i + 1) * 100);
            q.addProperty("prompt", "Q" + i);
            q.addProperty("answer", "A" + i);
            q.addProperty("image", imgName);
            if (i < 15) {
                String audName = "aud_" + i + ".wav";
                Files.write(lruDir.resolve(audName), wav);
                q.addProperty("audio", audName);
            }
            qs.add(q);
        }
        t0.add("questions", qs);
        themes.add(t0);
        r0.add("themes", themes);
        rounds.add(r0);
        root.add("rounds", rounds);
        Files.writeString(lruDir.resolve("lru_pack.json"), root.toString(), StandardCharsets.UTF_8);

        SiGamePackLoader lruLoader = new SiGamePackLoader();
        lruLoader.reload(lruDir);
        SiGamePack.Pack lruPack = lruLoader.getPack("lru_pack");
        check(lruPack != null && lruPack.imageCount() == 40 && lruPack.audioCount() == 15,
                "LRU stress pack registered 40 images & 15 audios lazily");
        if (lruPack != null) {
            int okImgs = 0, okAuds = 0;
            for (SiGamePack.Question q : lruPack.rounds().get(0).themes().get(0).questions()) {
                if (lruLoader.getImageBytes(q.imageKey()) != null) okImgs++;
                if (!q.audioKey().isBlank() && lruLoader.getAudioBlob(q.audioKey()) != null) okAuds++;
            }
            check(okImgs == 40 && okAuds == 15, "all 40 images & 15 audios loaded on demand");
            check(lruLoader.getCachedImageCount() == 32,
                    "image LRU strictly capped at 32 (actual=" + lruLoader.getCachedImageCount() + ")");
            check(lruLoader.getCachedAudioCount() == 12,
                    "audio LRU strictly capped at 12 (actual=" + lruLoader.getCachedAudioCount() + ")");
        }

        // 3. Corrupt .siq & malformed .json resilience alongside valid pack
        Path badDir = tmp.resolve("bad_packs");
        Files.createDirectories(badDir);
        Files.write(badDir.resolve("broken.siq"), new byte[]{0x01, 0x02, 0x03, 0x04});
        Files.writeString(badDir.resolve("broken.json"), "{ invalid json !!!", StandardCharsets.UTF_8);
        SiGamePackLoader badLoader = new SiGamePackLoader();
        badLoader.reload(badDir);
        check(badLoader.getFirstPack() != null && "winter_exodus".equals(badLoader.getFirstPack().id()),
                "corrupt packs do not block valid default pack loading");
        check(badLoader.getLastWarnings().size() >= 2,
                "corrupt .siq & .json recorded warnings (" + badLoader.getLastWarnings().size() + ")");

        // 4. Out-of-bounds slots, negative/overflow wagers, double-buzz race
        SiGameSession sess = new SiGameSession();
        UUID u0 = UUID.randomUUID();
        UUID u1 = UUID.randomUUID();
        sess.assignPlayer(0, u0, "P0", false);
        sess.assignPlayer(1, u1, "P1", false);
        check(sess.getSlot(-1) == null && sess.getSlot(99) == null, "out-of-bounds getSlot returns null safely");
        sess.setScore(0, 500);
        sess.setScore(1, 500);

        SiGamePack.Pack stressPack = new SiGamePack.Pack("stress", "Stress", "QA", "", "json", 0, 0, 0, List.of(
                new SiGamePack.Round("R1", false, List.of(
                        new SiGamePack.Theme("T1", List.of(
                                new SiGamePack.Question(100, SiGamePack.QuestionType.NORMAL, "Q1", "A1", "", "", "", "", "", "", "", "", 100, 100, 100, 100, List.of(), -1),
                                new SiGamePack.Question(200, SiGamePack.QuestionType.NORMAL, "Q2", "A2", "", "", "", "", "", "", "", "", 200, 200, 200, 200, List.of(), -1)
                        )),
                        new SiGamePack.Theme("T2", List.of(
                                new SiGamePack.Question(100, SiGamePack.QuestionType.NORMAL, "Q3", "A3", "", "", "", "", "", "", "", "", 100, 100, 100, 100, List.of(), -1)
                        ))
                )),
                new SiGamePack.Round("Final", true, List.of(
                        new SiGamePack.Theme("FT1", List.of(
                                new SiGamePack.Question(0, SiGamePack.QuestionType.FINAL, "FQ1", "FA1", "", "", "", "", "", "", "", "", 0, 0, 0, 0, List.of(), -1)
                        ))
                ))
        ));
        sess.setPack(stressPack);
        sess.startGame(stressPack);
        sess.setScore(0, 500);
        sess.setScore(1, 500);
        long now = 200_000L;
        sess.selectQuestion(0, 0, now);
        sess.toggleBuzzers(now);
        // Same-tick double buzz race: slot 0 wins, slot 1 ignored
        sess.onSlotBuzz(0, now + 10);
        sess.onSlotBuzz(1, now + 10);
        check(sess.getPhase() == SiGameSession.Phase.ANSWER_WAIT && sess.getActiveBuzzerSlot() == 0,
                "double buzz race keeps first buzzer slot=0");
        sess.judgeCorrect(now + 100);
        sess.returnToBoardOrNextRound();

        // Play remaining cells of Round 1 -> auto-advance to Final
        sess.selectQuestion(0, 1, now + 200);
        sess.toggleBuzzers(now + 200);
        sess.onSlotBuzz(1, now + 210);
        sess.judgeCorrect(now + 300);
        sess.returnToBoardOrNextRound();

        sess.selectQuestion(1, 0, now + 400);
        sess.toggleBuzzers(now + 400);
        sess.onSlotBuzz(0, now + 410);
        sess.judgeCorrect(now + 500);
        sess.returnToBoardOrNextRound();
        check(sess.getPhase() == SiGameSession.Phase.FINAL_THEMES,
                "finishing all Round 1 cells auto-advances to FINAL_THEMES");
        sess.startFinalWagers();
        check(sess.getPhase() == SiGameSession.Phase.FINAL_WAGERS, "startFinalWagers enters FINAL_WAGERS");

        // Negative & overflow wagers clamped safely
        sess.playerSetFinalWager(0, -500);
        sess.playerSetFinalWager(1, Integer.MAX_VALUE);
        check(sess.getSlot(0).finalWager == 1 && sess.getSlot(1).finalWager == sess.getSlot(1).score,
                "negative & overflow final wagers clamped to [1, score]");
        sess.startFinalQuestion(now + 600);
        sess.playerSubmitFinalAnswer(0, "FA1");
        sess.playerSubmitFinalAnswer(1, "wrong");
        sess.tick(now + 100_000L);
        check(sess.getPhase() == SiGameSession.Phase.FINAL_REVIEW, "final advances to FINAL_REVIEW");
        sess.judgeFinalSlot(0, true);
        sess.judgeFinalSlot(1, false);
        sess.openPodium();
        check(sess.getPhase() == SiGameSession.Phase.PODIUM, "multi-round stress run ends on PODIUM");
        check(sess.getQuestionsPlayedCount() >= 3, "questionsPlayedCount tracked across full run (" + sess.getQuestionsPlayedCount() + ")");
        check(sess.getSlot(0).score == 701 && sess.getSlot(1).score == 0,
                "final stress scores accurate (P0=701, P1=0; got " + sess.getSlot(0).score + ", " + sess.getSlot(1).score + ")");
    }

    private static byte[] makeTestPng() throws Exception {
        BufferedImage img = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(0x38BDF8));
        g.fillRect(0, 0, 32, 32);
        g.dispose();
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(img, "png", baos);
        return baos.toByteArray();
    }

    private static byte[] makeTestWav(int sampleRate, float seconds) {
        int samples = (int) (sampleRate * seconds);
        int dataLen = samples * 2;
        ByteArrayOutputStream out = new ByteArrayOutputStream(44 + dataLen);
        writeAscii(out, "RIFF");
        writeLE32(out, 36 + dataLen);
        writeAscii(out, "WAVE");
        writeAscii(out, "fmt ");
        writeLE32(out, 16);
        writeLE16(out, 1); // PCM
        writeLE16(out, 1); // mono
        writeLE32(out, sampleRate);
        writeLE32(out, sampleRate * 2);
        writeLE16(out, 2);
        writeLE16(out, 16);
        writeAscii(out, "data");
        writeLE32(out, dataLen);
        for (int i = 0; i < samples; i++) {
            short v = (short) (Math.sin(2.0 * Math.PI * 440.0 * i / sampleRate) * 16000.0);
            out.write(v & 0xFF);
            out.write((v >>> 8) & 0xFF);
        }
        return out.toByteArray();
    }

    /** Generates valid MPEG-1 Layer III 128 kbps 44100 Hz stereo silent frames (417 bytes each). */
    private static byte[] makeSilentMp3Frames(int frames) {
        final int frameLen = 417;
        ByteArrayOutputStream out = new ByteArrayOutputStream(frames * frameLen);
        for (int f = 0; f < frames; f++) {
            byte[] buf = new byte[frameLen];
            // MPEG-1 Layer III, no CRC, 128kbps (9), 44.1kHz (0), no padding (0), stereo
            buf[0] = (byte) 0xFF;
            buf[1] = (byte) 0xFB;
            buf[2] = (byte) 0x90;
            buf[3] = (byte) 0x00;
            out.write(buf, 0, frameLen);
        }
        return out.toByteArray();
    }

    private static void writeSiq(Path path, String xml, byte[] png, byte[] wav, byte[] mp3) throws Exception {
        try (ZipOutputStream z = new ZipOutputStream(Files.newOutputStream(path), StandardCharsets.UTF_8)) {
            putEntry(z, "content.xml", xml.getBytes(StandardCharsets.UTF_8));
            putEntry(z, "Images/q.png", png);
            putEntry(z, "Images/a.png", png);
            putEntry(z, "Audio/song.wav", wav);
            putEntry(z, "Audio/ans.mp3", mp3);
        }
    }

    private static void putEntry(ZipOutputStream z, String name, byte[] bytes) throws Exception {
        z.putNextEntry(new ZipEntry(name));
        z.write(bytes);
        z.closeEntry();
    }

    private static void writeAscii(ByteArrayOutputStream o, String s) {
        for (char c : s.toCharArray()) o.write(c);
    }

    private static void writeLE32(ByteArrayOutputStream o, int v) {
        o.write(v & 0xFF); o.write((v >>> 8) & 0xFF); o.write((v >>> 16) & 0xFF); o.write((v >>> 24) & 0xFF);
    }

    private static void writeLE16(ByteArrayOutputStream o, int v) {
        o.write(v & 0xFF); o.write((v >>> 8) & 0xFF);
    }
}
