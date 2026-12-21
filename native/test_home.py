"""Check the native Home reader against an isolated 0.8 layout and the APK contract."""
import pathlib, re, sqlite3, unittest, xml.etree.ElementTree as ET
app = pathlib.Path("android/app/src/main")
src = (app/"java/com/leanbitlab/ltvL/MainActivity.java").read_text()
class NativeHome(unittest.TestCase):
    def test_layout(self):
        db = sqlite3.connect(":memory:")
        db.executescript("""
        PRAGMA user_version=10;
        CREATE TABLE apps(package_name TEXT PRIMARY KEY, hidden INTEGER);
        CREATE TABLE categories(id INTEGER,name TEXT,columns_count INTEGER,type INTEGER,sort INTEGER,[order] INTEGER);
        CREATE TABLE apps_categories(app_package_name TEXT,category_id INTEGER,[order] INTEGER);
        INSERT INTO apps VALUES('a',0),('b',0),('hidden',1);
        INSERT INTO categories VALUES(4,'TV',5,0,0,2),(9,'Favorites',4,1,0,1);
        INSERT INTO apps_categories VALUES('a',4,1),('b',4,0);
        PRAGMA query_only=ON;
        """)
        queries = re.findall(r'db.rawQuery\("([^"]+)"',src)
        self.assertEqual(len(queries),3)
        self.assertEqual(db.execute(queries[0]).fetchall(),[("hidden",)])
        self.assertEqual([r[1] for r in db.execute(queries[1])],["Favorites","TV"])
        self.assertEqual(db.execute(queries[2],("4",)).fetchall(),[("b",),("a",)])
        self.assertIn("SQLiteDatabase.OPEN_READONLY",src)
        self.assertIn('getDir("flutter",0)',src)
        db.close()
    def test_components(self):
        attr="{http://schemas.android.com/apk/res/android}"
        manifest=ET.parse(app/"AndroidManifest.xml")
        activity={a.get(attr+"name"):a for a in manifest.findall("application/activity")}
        self.assertEqual(activity["com.omeda.arc.ClassicActivity"].get(attr+"exported"),"false")
        self.assertIn("android.intent.category.HOME",[x.get(attr+"name") for x in activity["com.omeda.arc.MainActivity"].iter("category")])
        receiver=manifest.find("application/receiver")
        self.assertEqual(receiver.get(attr+"permission"),"android.permission.DUMP")
        self.assertIn("extends Activity",src)
        self.assertNotIn("io.flutter.",src)
        self.assertIn("WallpaperRefreshReceiver.consumePending",src)
        self.assertIn("PackageManager.GET_META_DATA",src)
        self.assertIn("old.stopPlayback()",src)
if __name__=="__main__": unittest.main()
