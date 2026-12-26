"""Schema-compatibility and static APK/architecture contracts (not device tests)."""
import pathlib, re, sqlite3, subprocess, tempfile, unittest, xml.etree.ElementTree as ET
app = pathlib.Path("android/app/src/main")
java = app/"java/com/leanbitlab/ltvL"
src = (java/"MainActivity.java").read_text()
layout = (java/"NativeLayout.java").read_text()
art = (java/"NativeArtwork.java").read_text()
style = (java/"NativeAppearance.java").read_text()
class NativeHome(unittest.TestCase):
    def test_foreground_isolation(self):
        with tempfile.TemporaryDirectory() as out:
            subprocess.run(["javac","-d",out,str(java/"ForegroundPolicy.java"),"native/ForegroundPolicyTest.java"],check=True)
            subprocess.run(["java","-cp",out,"com.omeda.arc.ForegroundPolicyTest"],check=True)
        for signal in ("foregroundPolicy.focused=hasFocus", "foregroundPolicy.top=top", "foregroundPolicy.resumed=false", "Intent.ACTION_SCREEN_OFF"):
            self.assertIn(signal,src)
        suspend=src.split("private void suspendForeground(",1)[1].split("@Override protected void onPause",1)[0]
        for contract in ("foreground=false", "revision++", "stopVideo()", "artwork.active(false)", "WallpaperRefreshReceiver.setListener(null)", "removeCallbacks(poll)"):
            self.assertIn(contract,suspend)
        self.assertIn("foreground&&!closed&&revision==ticket",src)
        self.assertIn("if(!wallWorkCurrent(ticket))return providerUnavailable(uuid)",src)
        self.assertIn("artwork.trimInactive()",src)
        self.assertIn("activeEpoch==ticket",art)
    def test_layout(self):
        db = sqlite3.connect(":memory:")
        db.executescript("""
        PRAGMA user_version=10;
        CREATE TABLE apps(package_name TEXT PRIMARY KEY, hidden INTEGER,last_launched_at INTEGER);
        CREATE TABLE categories(id INTEGER,name TEXT,columns_count INTEGER,type INTEGER,sort INTEGER,row_height INTEGER,[order] INTEGER);
        CREATE TABLE apps_categories(app_package_name TEXT,category_id INTEGER,[order] INTEGER);
        CREATE TABLE launcher_spacers(id INTEGER,height INTEGER,[order] INTEGER);
        INSERT INTO apps VALUES('a',0,123),('b',0,NULL),('hidden',1,0);
        INSERT INTO categories VALUES(4,'TV',5,0,0,120,2),(9,'Favorites',4,1,0,80,1);
        INSERT INTO apps_categories VALUES('a',4,1),('b',4,0);
        INSERT INTO launcher_spacers VALUES(5,32,3);
        PRAGMA query_only=ON;
        """)
        queries = re.findall(r'sql.rawQuery\("([^"]+)"',layout)
        self.assertEqual(len(queries),4)
        self.assertEqual(db.execute(queries[0]).fetchall(),[("a",0,123),("b",0,None),("hidden",1,0)])
        self.assertEqual([r[1] for r in db.execute(queries[1])],["Favorites","TV"])
        self.assertEqual(db.execute(queries[2],("4",)).fetchall(),[("b",),("a",)])
        self.assertEqual(db.execute(queries[3]).fetchall(),[(5,32,3)])
        self.assertIn("SQLiteDatabase.OPEN_READONLY",layout)
        self.assertIn("all.protectedAll=true",layout)
        self.assertIn('getDir("flutter",0)',src)
        db.close()
    def test_resource_policy(self):
        with tempfile.TemporaryDirectory() as out:
            subprocess.run(["javac","-d",out,str(java/"ResourcePolicy.java"),"native/ResourcePolicyTest.java"],check=True)
            subprocess.run(["java","-cp",out,"com.omeda.arc.ResourcePolicyTest"],check=True)
        self.assertIn("invalidatedFlight.addAll(flight)",art)
        self.assertIn("holdNonessential(ResourcePolicy.PACKAGE_QUIET_MS)",src)
        self.assertIn("if(quietRemaining()>0)",src)
        self.assertIn("THREAD_PRIORITY_BACKGROUND",(java/"BackgroundWorkers.java").read_text())
    def test_codec_mode_policy(self):
        with tempfile.TemporaryDirectory() as out:
            subprocess.run(["javac","-d",out,str(java/"CodecModePolicy.java"),"native/CodecModePolicyTest.java"],check=True)
            subprocess.run(["java","-cp",out,"com.omeda.arc.CodecModePolicyTest"],check=True)
        player=(java/"HardwareWallpaperPlayer.java").read_text()
        self.assertIn("forceEnableMediaCodecAsynchronousQueueing()",player)
        self.assertIn("new ContentDataSource(context)",player)
        self.assertIn("removeOnLayoutChangeListener(rootSizeChanged)",player)
        self.assertIn("codecMode.reject(failed.experimentalAsync())",src)
        self.assertIn("if(!posterUri.equals(knownPoster)||",src)
        self.assertIn("uri.substring(prefix.length()).matches",src)
    def test_components(self):
        attr="{http://schemas.android.com/apk/res/android}"
        manifest=ET.parse(app/"AndroidManifest.xml")
        activity={a.get(attr+"name"):a for a in manifest.findall("application/activity")}
        self.assertNotIn("com.omeda.arc.ClassicActivity",activity)
        self.assertNotIn("flutter",ET.tostring(manifest.getroot(),encoding="unicode").lower())
        main=activity["com.omeda.arc.MainActivity"]
        self.assertIn("android.intent.category.HOME",[x.get(attr+"name") for x in main.iter("category")])
        self.assertEqual(main.get(attr+"theme"),"@style/NativeHomeTheme")
        receiver=manifest.find("application/receiver")
        self.assertEqual(receiver.get(attr+"permission"),"android.permission.DUMP")
        self.assertIn("extends Activity",src)
        self.assertNotIn("io.flutter.",src)
        self.assertIn("WallpaperRefreshReceiver.consumePending",src)
        self.assertIn("PackageManager.GET_META_DATA",src)
        self.assertIn("old.stopPlayback()",src)
    def test_bounded_artwork(self):
        self.assertIn("profile.artworkMb()*1024*1024",art)
        self.assertIn("networkCount>=1:localCount>=workers",art)
        self.assertIn("getGlobalVisibleRect",art)
        self.assertIn("postOnAnimation",art)
        self.assertIn("setDuration(105)",style)
        self.assertNotIn("RenderEffect",style)
    def test_compatibility_and_lifecycle(self):
        self.assertIn("queryWatch(projection,sortOrder)",src)
        self.assertIn("COLUMN_LAST_PLAYBACK_POSITION_MILLIS",src)
        self.assertIn('if(!foreground||!flag("native_video_enabled",true)',src)
        self.assertIn("if(root!=null)stopVideo()",src)
        self.assertIn("removeCallbacks(poll)",src)
        self.assertIn("takePersistableUriPermission",src)
        self.assertNotIn('ClassicActivity',src)
        self.assertNotIn('dev.flutter',pathlib.Path('android/settings.gradle').read_text())
        self.assertNotIn('dev.flutter',pathlib.Path('android/app/build.gradle').read_text())
    def test_powerbackdrop_video_contract(self):
        self.assertIn('com.power.powerbackdrop".equals(provider.serviceInfo.packageName)',src)
        self.assertIn('service.getPreferences()',src)
        self.assertIn('result.put("bytes",loadContentUriImage(posterUri))',src)
        self.assertIn('providerRetry<48',src)
        self.assertIn('player.setLooping(true);player.setVolume(0,0)',src)
        self.assertIn('MEDIA_INFO_VIDEO_RENDERING_START',src)
    def test_hardware_player_and_performance_policy(self):
        player=(java/"HardwareWallpaperPlayer.java").read_text()
        for contract in ("hardwareAccelerated","new SurfaceView","setVideoSurfaceView","setFixedSize","setTrackTypeDisabled(C.TRACK_TYPE_AUDIO","VIDEO_CHANGE_FRAME_RATE_STRATEGY_OFF","REPEAT_MODE_ONE","renderedOutputBufferCount"):
            self.assertIn(contract,player)
        self.assertIn("playHardware(source);return;",src)
        self.assertNotIn("recoverHardware(current,\"sustained low render throughput\")",src)
        sample=src.split("private void samplePlayback(){",1)[1].split("private void reportPlayback(",1)[0]
        self.assertIn("advanceFallbackTier(now)",sample)
        self.assertNotIn("recoverHardware(",sample)
        self.assertIn("wallpaper(true)",sample)
        self.assertIn('reportPlayback(current,"playing",poor?',sample)
        self.assertIn("profile.minBufferMs(),profile.maxBufferMs()",player)
        self.assertIn("Wallpaper buffering began",player)
        self.assertIn("Wallpaper loop/transition",player)
        self.assertIn("providerFallback<2",src)
        self.assertIn("reportPlayback",src)
        with tempfile.TemporaryDirectory() as out:
            subprocess.run(["javac","-d",out,str(java/"PlaybackHealth.java"),"native/PlaybackHealthTest.java"],check=True)
            subprocess.run(["java","-cp",out,"com.omeda.arc.PlaybackHealthTest"],check=True)
    def test_video_watchdog_policy_and_lifecycle(self):
        with tempfile.TemporaryDirectory() as out:
            subprocess.run(["javac","-d",out,str(java/"VideoWatchdog.java"),"native/VideoWatchdogTest.java"],check=True)
            subprocess.run(["java","-cp",out,"com.omeda.arc.VideoWatchdogTest"],check=True)
        self.assertIn("sample.frames(),sample.position(),sample.surfaceReady()",src)
        self.assertIn("videoWatchdog.failureDelay(now,memoryPressure)",src)
        trim=src.split("public void onTrimMemory(int level){",1)[1].split("private boolean canEnterWallpaperOnly()",1)[0]
        self.assertIn("artwork.trim(duration)",trim)
        self.assertIn("retaining foreground video",trim)
        self.assertNotIn("recoverHardware(",trim)
        self.assertIn("!foreground&&(hardwareVideo!=null||video!=null)",trim)
        self.assertIn("token!=hardwareGeneration",src)
        self.assertIn("token==hardwareGeneration",src)
        self.assertNotIn("failedUri",src)
        self.assertIn("if(uri.equals(retryVideoUri))return",src)
        self.assertIn("providerFallback==activeFallback",src)
        self.assertIn("resumeCachedVideo();",src)
        self.assertIn("wallReports.execute",src)
        self.assertIn("providerUnavailable(uuid)",src)
        self.assertIn("120000L",src)
        self.assertIn("videoWatchdog.canRestore(now)",src)
        self.assertIn("ui.removeCallbacks(videoCheck);ui.removeCallbacks(videoStartup);ui.removeCallbacks(videoRetry)",src)
        self.assertIn("retryVideoUri=source;",src)
        self.assertIn("content://com.power.powerbackdrop.wallpapers/media/",src)
    def test_dynamic_artwork_policy_and_lifecycle(self):
        with tempfile.TemporaryDirectory() as out:
            subprocess.run(["javac","-d",out,str(java/"AppArtworkPolicy.java"),"native/AppArtworkPolicyTest.java"],check=True)
            subprocess.run(["java","-cp",out,"com.omeda.arc.AppArtworkPolicyTest"],check=True)
        resolver=(java/"NativeAppArtwork.java").read_text()
        self.assertIn("getLeanbackLaunchIntentForPackage(pkg)",resolver)
        self.assertIn("getLaunchIntentForPackage(pkg)",resolver)
        self.assertIn("pm.getActivityInfo(component, 0)",resolver)
        self.assertIn("info.lastUpdateTime",resolver)
        self.assertIn("activity.targetActivity",resolver)
        self.assertIn("launcherApps.registerCallback(appChanges,ui)",src)
        self.assertIn("scheduleArtworkCheck(0)",src)
        self.assertIn("ui.removeCallbacks(appArtworkCheck)",src)
        self.assertIn("if(b!=null)return new NativeArtwork.Result(b,null)",src)
        self.assertLess(src.index("if(b!=null)return new NativeArtwork.Result(b,null)"),src.index("NativeAppArtwork.Source source=NativeAppArtwork.resolve(pm,pkg)"))
        self.assertIn("changed.forEach(artwork::invalidateIfCurrent)",src)
        self.assertIn("NativeLayout.samePresentation(snapshot,result)",src)
        self.assertIn("invalidatedFlight.remove(key)",art)
        self.assertIn("stale.contains(s.key())",art)
        self.assertIn("if(!show)for(String key:flight)",art)
    def test_wallpaper_idle_policy_and_lifecycle(self):
        with tempfile.TemporaryDirectory() as out:
            subprocess.run(["javac","-d",out,str(java/"HomeIdlePolicy.java"),"native/HomeIdlePolicyTest.java"],check=True)
            subprocess.run(["java","-cp",out,"com.omeda.arc.HomeIdlePolicyTest"],check=True)
        enter=src.split("private void enterWallpaperOnly(){",1)[1].split("private void exitWallpaperOnly(){",1)[0]
        leave=src.split("private void exitWallpaperOnly(){",1)[1].split("@Override public void onWindowFocusChanged",1)[0]
        self.assertIn("artwork.active(false)",enter)
        self.assertIn("ui.removeCallbacks(watchPoll)",enter)
        self.assertIn("artwork.active(foreground)",leave)
        self.assertIn("groupsRenderDeferred",leave)
        self.assertIn("watchRenderDeferred",leave)
        self.assertIn("if(wallpaperOnly){deferredWatchForce|=force;return;}",src)
        self.assertIn("root.setBackground(shown?null:fallbackGradient)",src)
        self.assertIn("if(!sample.surfaceReady())showVideoFrame(false)",src)
        self.assertIn("current.getBitmap()==bitmap",art)
        self.assertIn("scroll.setVisibility(View.INVISIBLE)",enter)
        self.assertIn("shade.setVisibility(View.INVISIBLE)",enter)
        self.assertIn("FOCUS_BLOCK_DESCENDANTS",enter)
        self.assertIn("scroll.setVisibility(View.VISIBLE)",leave)
        self.assertIn("focusViews.get(wallpaperFocus)",leave)
        self.assertIn("!wallpaperOnly&&flag",src)
        for method in (enter,leave):
            self.assertNotIn("stopVideo()",method)
            self.assertNotIn("wallpaper(",method)
            self.assertNotIn("setContentView(",method)
        self.assertIn("ui.removeCallbacks(wallpaperIdle)",src.split("private void suspendForeground(",1)[1].split("protected void onPause()",1)[0])
        self.assertIn('reconcileForeground("window-focus="+hasFocus)',src)
        self.assertIn("number(\"wallpaper_idle_seconds\",30)",src)
        self.assertIn("wallpaperWakeKeys.consume",src)
        self.assertIn("HomeIdlePolicy.java",pathlib.Path("android/app/build.gradle").read_text())
if __name__=="__main__": unittest.main()


