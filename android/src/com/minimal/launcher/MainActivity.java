package com.minimal.launcher;

import android.app.Activity;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.provider.*;
import android.text.*;
import android.view.*;
import android.view.animation.*;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.*;

public class MainActivity extends Activity {
    SharedPreferences prefs;
    boolean dark, textOnly, drawerOpen, drawerGrid, aboutOpen;
    String animEffect;
    LinearLayout root, homeView, drawerView, aboutView, favBox, widgetBox, appList;
    TextView clockTv, dateTv, batteryTv, calendarTv, greetingTv;
    EditText searchBox;
    List<AppInfo> apps = new ArrayList<AppInfo>();
    Handler handler = new Handler(Looper.getMainLooper());
    float downY;

    static class AppInfo { String label, pkg, cls; Drawable icon; }

    int bg(){ return dark? Color.BLACK : Color.WHITE; }
    int fg(){ return dark? Color.WHITE : Color.BLACK; }
    int muted(){ return dark? Color.rgb(170,170,170) : Color.rgb(100,100,100); }
    int card(){ return dark? Color.rgb(24,24,24) : Color.rgb(242,242,242); }
    int dp(int v){ return (int)(v*getResources().getDisplayMetrics().density); }

    @Override protected void onCreate(Bundle b){
        super.onCreate(b);
        prefs=getSharedPreferences("minimal",MODE_PRIVATE);
        dark=prefs.getBoolean("dark",true);
        textOnly=prefs.getBoolean("textOnly",false);
        drawerGrid=prefs.getBoolean("drawerGrid",true);
        animEffect=prefs.getString("animEffect","bounce");
        buildUi();
        loadApps();
        tick();
    }
    @Override protected void onResume(){ super.onResume(); loadApps(); renderHome(); tick(); }
    @Override protected void onNewIntent(Intent i){ super.onNewIntent(i); showHome(); }

    void buildUi(){
        root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(bg()); root.setPadding(dp(22),dp(36),dp(22),dp(10));
        setContentView(root);

        // top bar
        LinearLayout top=new LinearLayout(this); top.setGravity(Gravity.CENTER_VERTICAL);
        TextView title=tv("Minimal",18,true,fg()); top.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        top.addView(iconBtn(dark?"☀":"◐",new View.OnClickListener(){public void onClick(View v){
            dark=!dark; prefs.edit().putBoolean("dark",dark).apply(); buildUi(); renderHome(); if(drawerOpen)showDrawer(); else if(aboutOpen)showAbout(); }}));
        top.addView(iconBtn("Aa",new View.OnClickListener(){public void onClick(View v){
            textOnly=!textOnly; prefs.edit().putBoolean("textOnly",textOnly).apply(); buildUi(); renderHome(); if(aboutOpen)showAbout();
            toast(textOnly?"Text-only style on":"Icons on"); }}));
        top.addView(iconBtn("⚙",new View.OnClickListener(){public void onClick(View v){ showSettings(); }}));
        root.addView(top);

        homeView=new LinearLayout(this); homeView.setOrientation(LinearLayout.VERTICAL);
        ScrollView hs=new ScrollView(this); hs.addView(homeView);
        root.addView(hs,new LinearLayout.LayoutParams(-1,0,1));

        greetingTv=tv("",15,false,muted()); greetingTv.setPadding(0,dp(28),0,0); homeView.addView(greetingTv);
        clockTv=tv("",72,true,fg()); homeView.addView(clockTv);
        dateTv=tv("",18,false,muted()); homeView.addView(dateTv);

        widgetBox=new LinearLayout(this); widgetBox.setOrientation(LinearLayout.VERTICAL);
        widgetBox.setPadding(0,dp(22),0,0); homeView.addView(widgetBox);

        TextView favTitle=tv("Favourites",13,true,muted()); favTitle.setPadding(0,dp(26),0,dp(8)); homeView.addView(favTitle);
        favBox=new LinearLayout(this); favBox.setOrientation(LinearLayout.VERTICAL); homeView.addView(favBox);

        // search pill
        TextView searchPill=tv("⌕  Search apps",16,false,muted());
        searchPill.setBackground(rounded(card(),28)); searchPill.setPadding(dp(18),dp(14),dp(18),dp(14));
        LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(-1,-2); sp.topMargin=dp(26);
        searchPill.setOnClickListener(new View.OnClickListener(){public void onClick(View v){showDrawer();}});
        homeView.addView(searchPill,sp);
        TextView swipe=tv("Swipe up for all apps  ↑",13,false,muted()); swipe.setGravity(Gravity.CENTER);
        swipe.setPadding(0,dp(14),0,dp(8)); homeView.addView(swipe);

        // dock
        LinearLayout dock=new LinearLayout(this); dock.setGravity(Gravity.CENTER);
        dock.addView(dockBtn("☎","Phone",Intent.ACTION_DIAL,null));
        dock.addView(dockBtn("✉","Messages",Intent.ACTION_MAIN,"vnd.android-dir/mms-sms"));
        dock.addView(dockBtn("◎","Camera",MediaStore.ACTION_IMAGE_CAPTURE,null));
        dock.addView(dockBtn("◍","Browser",Intent.ACTION_VIEW,"https://www.google.com"));
        homeView.addView(dock);

        // drawer
        drawerView=new LinearLayout(this); drawerView.setOrientation(LinearLayout.VERTICAL);
        drawerView.setVisibility(View.GONE);
        LinearLayout dh=new LinearLayout(this); dh.setGravity(Gravity.CENTER_VERTICAL);
        dh.addView(iconBtn("←",new View.OnClickListener(){public void onClick(View v){showHome();}}));
        TextView dt=tv("All apps",20,true,fg()); dh.addView(dt,new LinearLayout.LayoutParams(0,-2,1));
        dh.addView(iconBtn(drawerGrid?"☰":"▦",new View.OnClickListener(){public void onClick(View v){
            drawerGrid=!drawerGrid; prefs.edit().putBoolean("drawerGrid",drawerGrid).apply();
            buildUi(); showDrawer(); toast(drawerGrid?"Grid view":"List view"); }}));
        drawerView.addView(dh);
        searchBox=new EditText(this); searchBox.setHint("Search apps…"); searchBox.setSingleLine(true);
        searchBox.setTextColor(fg()); searchBox.setHintTextColor(muted());
        searchBox.setBackground(rounded(card(),24)); searchBox.setPadding(dp(16),dp(12),dp(16),dp(12));
        searchBox.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){ renderApps(s.toString()); }
            public void afterTextChanged(Editable s){}});
        LinearLayout.LayoutParams sbp=new LinearLayout.LayoutParams(-1,-2); sbp.topMargin=dp(12); sbp.bottomMargin=dp(8);
        drawerView.addView(searchBox,sbp);
        TextView hint=tv("Tap to open • Long-press to favourite ★",12,false,muted()); drawerView.addView(hint);
        ScrollView ds=new ScrollView(this); appList=new LinearLayout(this); appList.setOrientation(LinearLayout.VERTICAL);
        ds.addView(appList); drawerView.addView(ds,new LinearLayout.LayoutParams(-1,0,1));
        // drawer replaces scroll area: add as second weighted child, toggle visibility
        root.addView(drawerView,new LinearLayout.LayoutParams(-1,0,1));
        drawerView.setVisibility(View.GONE);
        // hide home scroll when drawer open via tag
        hs.setTag("homeScroll");

        // about page
        aboutView=new LinearLayout(this); aboutView.setOrientation(LinearLayout.VERTICAL);
        aboutView.setVisibility(View.GONE);
        LinearLayout ah=new LinearLayout(this); ah.setGravity(Gravity.CENTER_VERTICAL);
        ah.addView(iconBtn("←",new View.OnClickListener(){public void onClick(View v){showHome();}}));
        TextView at=tv("About",20,true,fg()); ah.addView(at,new LinearLayout.LayoutParams(0,-2,1));
        aboutView.addView(ah);
        ScrollView as=new ScrollView(this);
        LinearLayout aboutBody=new LinearLayout(this); aboutBody.setOrientation(LinearLayout.VERTICAL);
        aboutBody.setPadding(0,dp(18),0,dp(18));
        TextView appName=tv("Minimal Launcher",28,true,fg()); aboutBody.addView(appName);
        TextView tagline=tv("Minimalistic simple launcher",15,false,muted());
        tagline.setPadding(0,dp(4),0,dp(18)); aboutBody.addView(tagline);
        aboutBody.addView(aboutCard("App details",appDetailsText()));
        aboutBody.addView(aboutCard("Features",
            "• White and dark mode\n"+
            "• Minimal home screen with clock and date\n"+
            "• Swipe-up app drawer with search\n"+
            "• App drawer grid / list view option\n"+
            "• App icon animation: Bounce, Scale, Fade or Off\n"+
            "• Favourites and dock apps\n"+
            "• Built-in Battery, Calendar and Focus widgets\n"+
            "• Text-only style option\n"+
            "• Set as default Home launcher"));
        aboutBody.addView(aboutCard("Copyright",
            "© Copyrights @ dheerajbaskaran\nAll Rights Reserved @Dheerajbaskaran"));
        as.addView(aboutBody);
        aboutView.addView(as,new LinearLayout.LayoutParams(-1,0,1));
        root.addView(aboutView,new LinearLayout.LayoutParams(-1,0,1));
        aboutView.setVisibility(View.GONE);

        TextView rights=tv("All Rights Reserved @Dheerajbaskaran",10,false,muted());
        rights.setGravity(Gravity.LEFT); rights.setPadding(0,dp(6),0,0); root.addView(rights);
    }

    View homeScroll(){ return root.findViewWithTag("homeScroll"); }
    void showDrawer(){ drawerOpen=true; aboutOpen=false; homeScroll().setVisibility(View.GONE); aboutView.setVisibility(View.GONE); drawerView.setVisibility(View.VISIBLE);
        renderApps(searchBox.getText().toString());
        if(!"off".equals(animEffect)){
            drawerView.setAlpha(0f); drawerView.setTranslationY(dp(36));
            drawerView.animate().alpha(1f).translationY(0f).setDuration(280)
                .setInterpolator(new DecelerateInterpolator()).start();
        } else { drawerView.setAlpha(1f); drawerView.setTranslationY(0f); }
        searchBox.requestFocus(); }
    void showHome(){ drawerOpen=false; aboutOpen=false; if(drawerView!=null){drawerView.setVisibility(View.GONE); if(aboutView!=null)aboutView.setVisibility(View.GONE); homeScroll().setVisibility(View.VISIBLE);} renderHome(); }
    void showAbout(){ aboutOpen=true; drawerOpen=false; homeScroll().setVisibility(View.GONE); drawerView.setVisibility(View.GONE); aboutView.setVisibility(View.VISIBLE); }
    View aboutCard(String title,String body){
        LinearLayout c=new LinearLayout(this); c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(rounded(card(),20)); c.setPadding(dp(16),dp(14),dp(16),dp(14));
        c.addView(tv(title,13,true,muted()));
        TextView b=tv(body,15,false,fg()); b.setPadding(0,dp(8),0,0); b.setLineSpacing(dp(3),1f); c.addView(b);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2); lp.bottomMargin=dp(12); c.setLayoutParams(lp);
        return c;
    }
    String appDetailsText(){
        String version="1.2"; long code=3;
        try{ PackageInfo pi=getPackageManager().getPackageInfo(getPackageName(),0);
            if(pi.versionName!=null) version=pi.versionName;
            code=Build.VERSION.SDK_INT>=28? pi.getLongVersionCode() : pi.versionCode;
        }catch(Exception e){}
        return "App name: Minimal Launcher\n"+
            "Version: "+version+" (code "+code+")\n"+
            "Package: "+getPackageName()+"\n"+
            "Type: Android Home launcher\n"+
            "Style: Minimalistic, white and dark mode";
    }

    void renderHome(){
        if(clockTv==null) return;
        tickText();
        // widgets
        widgetBox.removeAllViews();
        if(prefs.getBoolean("wBattery",true)) widgetBox.addView(widgetCard("🔋 Battery",batteryText()));
        if(prefs.getBoolean("wCalendar",true)) widgetBox.addView(widgetCard("📅 Calendar",
            new SimpleDateFormat("EEEE, d MMMM yyyy",Locale.getDefault()).format(new Date())));
        if(prefs.getBoolean("wQuote",true)) widgetBox.addView(widgetCard("✦ Focus","Less, but better."));
        // favourites
        favBox.removeAllViews();
        Set<String> favs=prefs.getStringSet("favs",new HashSet<String>());
        int shown=0;
        for(AppInfo a:apps){ if(favs.contains(a.pkg+"/"+a.cls)){ favBox.addView(appRow(a)); shown++; } }
        if(shown==0){
            // sensible defaults: first few common apps if present
            String[] want={"com.whatsapp","com.android.chrome","com.google.android.youtube","com.google.android.apps.photos"};
            for(String w:want) for(AppInfo a:apps) if(a.pkg.equals(w)&&shown<4){ favBox.addView(appRow(a)); shown++; }
        }
        if(shown==0) favBox.addView(tv("Long-press any app in the drawer to add favourites.",14,false,muted()));
    }

    View widgetCard(String title,String body){
        LinearLayout c=new LinearLayout(this); c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(rounded(card(),20)); c.setPadding(dp(16),dp(12),dp(16),dp(12));
        c.addView(tv(title,13,true,muted())); c.addView(tv(body,17,false,fg()));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2); lp.bottomMargin=dp(10); c.setLayoutParams(lp);
        return c;
    }
    String batteryText(){
        Intent i=registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if(i==null) return "—";
        int level=i.getIntExtra(BatteryManager.EXTRA_LEVEL,-1), scale=i.getIntExtra(BatteryManager.EXTRA_SCALE,100);
        int status=i.getIntExtra(BatteryManager.EXTRA_STATUS,-1);
        int pct=scale>0? level*100/scale : level;
        return pct+"%"+(status==BatteryManager.BATTERY_STATUS_CHARGING?" • Charging":"");
    }

    void renderApps(String q){
        if(appList==null) return; appList.removeAllViews();
        String query=q==null?"":q.trim().toLowerCase(Locale.getDefault());
        List<AppInfo> shown=new ArrayList<AppInfo>();
        for(AppInfo a:apps) if(query.length()==0||a.label.toLowerCase(Locale.getDefault()).contains(query)) shown.add(a);
        if(shown.isEmpty()){ appList.addView(tv("No apps found for “"+q+"”",15,false,muted())); return; }
        int idx=0;
        if(drawerGrid){
            LinearLayout row=null;
            for(AppInfo a:shown){
                if(idx%4==0){ row=new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL);
                    appList.addView(row,new LinearLayout.LayoutParams(-1,-2)); }
                View cell=appCell(a);
                row.addView(cell,new LinearLayout.LayoutParams(0,-2,1));
                stagger(cell,idx); idx++;
            }
            // pad last row so cells keep quarter width
            while(idx%4!=0){ View pad=new View(this); row.addView(pad,new LinearLayout.LayoutParams(0,1,1)); idx++; }
        } else {
            for(AppInfo a:shown){ View r=appRow(a); appList.addView(r); stagger(r,idx); idx++; }
        }
    }

    void stagger(final View v,int idx){
        if("off".equals(animEffect)) return;
        v.setAlpha(0f);
        if("bounce".equals(animEffect)){ v.setTranslationY(dp(22)); v.setScaleX(0.85f); v.setScaleY(0.85f); }
        else if("scale".equals(animEffect)){ v.setScaleX(0.7f); v.setScaleY(0.7f); }
        v.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
            .setStartDelay(Math.min(idx,24)*28L).setDuration(320)
            .setInterpolator("bounce".equals(animEffect)? new OvershootInterpolator(1.6f) : new DecelerateInterpolator())
            .start();
    }

    View appCell(final AppInfo a){
        LinearLayout c=new LinearLayout(this); c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER_HORIZONTAL); c.setPadding(dp(4),dp(12),dp(4),dp(12));
        c.setMinimumHeight(dp(96));
        if(!textOnly && a.icon!=null){
            ImageView iv=new ImageView(this); iv.setImageDrawable(a.icon);
            c.addView(iv,new LinearLayout.LayoutParams(dp(52),dp(52)));
        } else {
            TextView letter=tv(a.label.length()>0?a.label.substring(0,1).toUpperCase(Locale.getDefault()):"?",26,true,fg());
            letter.setGravity(Gravity.CENTER); letter.setBackground(rounded(card(),26));
            c.addView(letter,new LinearLayout.LayoutParams(dp(52),dp(52)));
        }
        Set<String> favs=prefs.getStringSet("favs",new HashSet<String>());
        boolean fav=favs.contains(a.pkg+"/"+a.cls);
        TextView label=tv(a.label+(fav?" ★":""),12,false,fg());
        label.setGravity(Gravity.CENTER); label.setMaxLines(2); label.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams ll=new LinearLayout.LayoutParams(-1,-2); ll.topMargin=dp(6);
        c.addView(label,ll);
        c.setOnClickListener(new View.OnClickListener(){public void onClick(View v){ tapLaunch(v,a); }});
        c.setOnLongClickListener(new View.OnLongClickListener(){public boolean onLongClick(View v){ toggleFav(a); return true; }});
        return c;
    }

    void toggleFav(AppInfo a){
        Set<String> f=new HashSet<String>(prefs.getStringSet("favs",new HashSet<String>()));
        String key=a.pkg+"/"+a.cls;
        if(f.contains(key)){ f.remove(key); toast("Removed from favourites"); }
        else { f.add(key); toast("Added to favourites ★"); }
        prefs.edit().putStringSet("favs",f).apply(); renderHome();
        if(drawerOpen) renderApps(searchBox.getText().toString());
    }

    void tapLaunch(final View v,final AppInfo a){
        if("off".equals(animEffect)){ launch(a); return; }
        v.animate().cancel();
        if("bounce".equals(animEffect)){
            v.animate().scaleX(0.82f).scaleY(0.82f).setDuration(90).withEndAction(new Runnable(){public void run(){
                v.animate().scaleX(1.12f).scaleY(1.12f).setDuration(130)
                 .setInterpolator(new OvershootInterpolator(2.2f))
                 .withEndAction(new Runnable(){public void run(){
                     v.setScaleX(1f); v.setScaleY(1f); launch(a); }}).start(); }}).start();
        } else if("scale".equals(animEffect)){
            v.animate().scaleX(1.18f).scaleY(1.18f).alpha(0.65f).setDuration(180)
             .withEndAction(new Runnable(){public void run(){
                 v.setScaleX(1f); v.setScaleY(1f); v.setAlpha(1f); launch(a); }}).start();
        } else { // fade
            v.animate().alpha(0.25f).setDuration(160)
             .withEndAction(new Runnable(){public void run(){ v.setAlpha(1f); launch(a); }}).start();
        }
    }

    View appRow(final AppInfo a){
        LinearLayout r=new LinearLayout(this); r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(6),dp(10),dp(6),dp(10)); r.setMinimumHeight(dp(56));
        if(!textOnly && a.icon!=null){
            ImageView iv=new ImageView(this); iv.setImageDrawable(a.icon);
            r.addView(iv,new LinearLayout.LayoutParams(dp(42),dp(42)));
            View spacer=new View(this); r.addView(spacer,new LinearLayout.LayoutParams(dp(14),1));
        }
        Set<String> favs=prefs.getStringSet("favs",new HashSet<String>());
        boolean fav=favs.contains(a.pkg+"/"+a.cls);
        TextView label=tv(a.label+(fav?"  ★":""),18,false,fg());
        r.addView(label,new LinearLayout.LayoutParams(0,-2,1));
        r.setOnClickListener(new View.OnClickListener(){public void onClick(View v){ tapLaunch(v,a); }});
        r.setOnLongClickListener(new View.OnLongClickListener(){public boolean onLongClick(View v){ toggleFav(a); return true; }});
        return r;
    }

    void launch(AppInfo a){
        try{
            Intent i=new Intent(Intent.ACTION_MAIN); i.addCategory(Intent.CATEGORY_LAUNCHER);
            i.setComponent(new ComponentName(a.pkg,a.cls));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            startActivity(i);
        }catch(Exception e){ toast("Could not open "+a.label); }
    }

    void loadApps(){
        try{
            Intent main=new Intent(Intent.ACTION_MAIN,null); main.addCategory(Intent.CATEGORY_LAUNCHER);
            List<ResolveInfo> list=getPackageManager().queryIntentActivities(main,0);
            Map<String,AppInfo> map=new TreeMap<String,AppInfo>(String.CASE_INSENSITIVE_ORDER);
            for(ResolveInfo ri:list){
                if(ri.activityInfo==null) continue;
                String pkg=ri.activityInfo.packageName;
                if(pkg.equals(getPackageName())) continue;
                AppInfo a=new AppInfo(); a.pkg=pkg; a.cls=ri.activityInfo.name;
                CharSequence l=ri.loadLabel(getPackageManager()); a.label=l==null?pkg:l.toString();
                try{ a.icon=ri.loadIcon(getPackageManager()); }catch(Exception e){}
                if(!map.containsKey(a.label+"|"+pkg)) map.put(a.label+"|"+pkg,a);
            }
            apps=new ArrayList<AppInfo>(map.values());
            Collections.sort(apps,new Comparator<AppInfo>(){public int compare(AppInfo x,AppInfo y){
                return x.label.compareToIgnoreCase(y.label); }});
        }catch(Exception e){ apps=new ArrayList<AppInfo>(); }
    }

    void showSettings(){
        final String[] items={"Set as default launcher","Dark mode","White mode","Text-only style",
            "App drawer: "+(drawerGrid?"Grid ▦":"List ☰")+" (tap to change)",
            "Icon animation: "+animEffect+" (tap to change)",
            "Battery widget","Calendar widget","Focus widget","About","App info"};
        new android.app.AlertDialog.Builder(this).setTitle("Minimal Launcher")
            .setItems(items,new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){
                switch(w){
                    case 0: openDefaultHome(); break;
                    case 1: dark=true; prefs.edit().putBoolean("dark",true).apply(); buildUi(); renderHome(); if(aboutOpen)showAbout(); break;
                    case 2: dark=false; prefs.edit().putBoolean("dark",false).apply(); buildUi(); renderHome(); if(aboutOpen)showAbout(); break;
                    case 3: textOnly=!textOnly; prefs.edit().putBoolean("textOnly",textOnly).apply(); buildUi(); renderHome(); if(aboutOpen)showAbout(); break;
                    case 4: drawerGrid=!drawerGrid; prefs.edit().putBoolean("drawerGrid",drawerGrid).apply();
                        buildUi(); renderHome(); if(aboutOpen)showAbout(); toast(drawerGrid?"Grid view":"List view"); break;
                    case 5: showAnimSettings(); break;
                    case 6: togglePref("wBattery"); break;
                    case 7: togglePref("wCalendar"); break;
                    case 8: togglePref("wQuote"); break;
                    case 9: showAbout(); break;
                    case 10: try{ startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:"+getPackageName()))); }catch(Exception e){} break;
                }}})
            .setNegativeButton("Close",null).show();
    }
    void showAnimSettings(){
        final String[] opts={"bounce","scale","fade","off"};
        final String[] labels={"Bounce","Scale","Fade","Off (no animation)"};
        int cur=0; for(int i=0;i<opts.length;i++) if(opts[i].equals(animEffect)) cur=i;
        new android.app.AlertDialog.Builder(this).setTitle("App icon animation effect")
            .setSingleChoiceItems(labels,cur,new DialogInterface.OnClickListener(){
                public void onClick(DialogInterface d,int w){
                    animEffect=opts[w]; prefs.edit().putString("animEffect",animEffect).apply();
                    toast("Icon animation: "+labels[w]); d.dismiss();
                    if(drawerOpen) renderApps(searchBox.getText().toString());
                }})
            .setNegativeButton("Close",null).show();
    }
    void togglePref(String k){ prefs.edit().putBoolean(k,!prefs.getBoolean(k,true)).apply(); renderHome(); }
    void openDefaultHome(){
        try{ startActivity(new Intent(Settings.ACTION_HOME_SETTINGS)); }
        catch(Exception e){
            try{ startActivity(new Intent(Settings.ACTION_SETTINGS)); }
            catch(Exception e2){ toast("Settings → Apps → Default apps → Home app → Minimal Launcher"); }
        }
        toast("Choose Minimal Launcher as Home app");
    }

    View dockBtn(String icon,String label,final String action,final String data){
        LinearLayout b=new LinearLayout(this); b.setOrientation(LinearLayout.VERTICAL); b.setGravity(Gravity.CENTER);
        b.setPadding(dp(14),dp(8),dp(14),dp(8)); b.setMinimumWidth(dp(64)); b.setMinimumHeight(dp(56));
        b.addView(tv(icon,22,false,fg())); TextView l=tv(label,11,false,muted()); l.setGravity(Gravity.CENTER); b.addView(l);
        b.setOnClickListener(new View.OnClickListener(){public void onClick(View v){
            try{
                Intent i;
                if("vnd.android-dir/mms-sms".equals(data)){ i=new Intent(Intent.ACTION_MAIN); i.setType(data); }
                else if(data!=null && data.startsWith("http")) i=new Intent(action,Uri.parse(data));
                else i=new Intent(action);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(i);
            }catch(Exception e){ toast("App not available"); } }});
        return b;
    }

    TextView tv(String s,int size,boolean bold,int color){
        TextView t=new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color);
        if(bold) t.setTypeface(Typeface.DEFAULT_BOLD); return t;
    }
    TextView iconBtn(String s,View.OnClickListener c){
        TextView t=tv(s,18,true,fg()); t.setGravity(Gravity.CENTER);
        t.setMinimumWidth(dp(48)); t.setMinimumHeight(dp(48)); t.setPadding(dp(8),dp(8),dp(8),dp(8));
        t.setOnClickListener(c); return t;
    }
    GradientDrawable rounded(int color,int radius){
        GradientDrawable g=new GradientDrawable(); g.setColor(color); g.setCornerRadius(dp(radius)); return g;
    }
    void toast(String s){ Toast.makeText(this,s,Toast.LENGTH_SHORT).show(); }

    void tickText(){
        Date now=new Date();
        int h=Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        greetingTv.setText(h<12?"Good morning":h<17?"Good afternoon":"Good evening");
        clockTv.setText(new SimpleDateFormat("h:mm",Locale.getDefault()).format(now));
        dateTv.setText(new SimpleDateFormat("EEEE, d MMMM",Locale.getDefault()).format(now));
    }
    void tick(){
        handler.removeCallbacksAndMessages(null);
        handler.postDelayed(new Runnable(){public void run(){ if(clockTv!=null){tickText(); renderHome();} tick(); }},30000);
    }

    @Override public boolean dispatchTouchEvent(MotionEvent e){
        if(!drawerOpen && !aboutOpen){
            if(e.getAction()==MotionEvent.ACTION_DOWN) downY=e.getY();
            if(e.getAction()==MotionEvent.ACTION_UP && downY-e.getY()>dp(90)){ showDrawer(); return true; }
        }
        return super.dispatchTouchEvent(e);
    }
    @Override public void onBackPressed(){ if(drawerOpen||aboutOpen) showHome(); /* launcher: stay home */ }
}
