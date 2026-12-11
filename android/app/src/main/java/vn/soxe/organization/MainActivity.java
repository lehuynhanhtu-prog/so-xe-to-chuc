package vn.soxe.organization;

import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ReplacementSpan;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.*;
import androidx.fragment.app.FragmentActivity;
import androidx.core.content.FileProvider;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.function.Consumer;

/** Native Android Views backed by the single-owner Apps Script service. */
public class MainActivity extends FragmentActivity {
    private static final int PICK_FILE=103, SAVE_FILE=104;
    // Bảng màu thống nhất với giao diện web 4.8.6: chữ xanh than, màu chính xanh lá đậm, nền xám xanh nhạt.
    private static final int INK=Color.rgb(19,41,61), BLUE=Color.rgb(23,106,101), PRIMARY_DARK=Color.rgb(15,79,75), PAPER=Color.rgb(242,245,247), LINE=Color.rgb(219,227,233), MUTED=Color.rgb(93,113,132), TINT=Color.rgb(230,242,240), GREEN=Color.rgb(43,138,102), ORANGE=Color.rgb(225,123,24), PURPLE=Color.rgb(117,82,168), TEAL=Color.rgb(20,125,145), RED=Color.rgb(181,54,48);
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private SharedPreferences prefs;
    private LedgerEngine engine;
    private BiometricVault vault;
    private RememberedLogin remembered;
    private boolean rememberChoice=true,autoLoginTried;
    private LoginAttempt loginAttempt;
    private Typeface fontRegular=Typeface.DEFAULT,fontBold=Typeface.DEFAULT_BOLD;
    private static final Pattern PLATE=Pattern.compile("^[0-9]{2}[A-ZĐ][A-Z0-9]{0,2}-[0-9]{3}\\.?[0-9]{1,2}");
    private LinearLayout root,body,header,headerActions;
    private TextView headerSubtitle;
    private TextView status;
    private JSONObject state,presentation;
    private boolean ready,busy,stopped,homeScreen;
    private String page="Tổng quan",loginName="",loginPassword="";
    private String filterCar="",filterCategory="",filterFrom="",filterTo="";
    private Consumer<JSONObject> attachmentPicked;
    private Consumer<String> backupPicked;
    private byte[] exportBytes;
    public static final class LoginAttempt extends ViewModel {
        String username="",password="";
        boolean pending;
        public LoginAttempt(){}
        void begin(String username,String password,boolean ignored){this.username=username;this.password=password;pending=true;}
        void finish(){password="";pending=false;}
        void clear(){username=password="";pending=false;}
    }
    private final Runnable automaticSync=new Runnable(){
        @Override public void run(){
            if(!stopped&&state!=null&&!busy) operation("read",obj(),r->{if(homeScreen)render();},false);
            handler.postDelayed(this,60000);
        }
    };
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);
        // Báo cáo và hướng dẫn sử dụng cần ảnh chụp màn hình; không chặn chức năng
        // chụp/quay màn hình của Android trên bất kỳ trang nào của ứng dụng.
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        loadFonts();
        prefs=getSharedPreferences("native-cloud",MODE_PRIVATE);
        loginAttempt=new ViewModelProvider(this).get(LoginAttempt.class);
        remembered=new RememberedLogin(prefs);
        if(loginAttempt.pending){loginName=loginAttempt.username;loginPassword=loginAttempt.password;}
        vault=new BiometricVault(this);
        login();
        if(status!=null)status.setText("Đang kiểm tra cấu hình máy chủ…");
        ServiceEndpointResolver.resolveAsync(this,endpoint->handler.post(()->{
            if(isFinishing()||isDestroyed())return;
            engine=new LedgerEngine(this,endpoint,()->{ready=true;if(status!=null)status.setText("Sẵn sàng");resumePendingLogin();autoLogin();});
            if(root!=null)engine.attachTo(root);
        }));
        handler.postDelayed(automaticSync,60000);
    }
    @Override protected void onStart(){super.onStart();stopped=false;}
    @Override protected void onStop(){super.onStop();stopped=true;}
    @Override protected void onDestroy(){handler.removeCallbacksAndMessages(null);io.shutdownNow();if(engine!=null)engine.destroy();super.onDestroy();}
    private static JSONObject obj(Object...values){
        JSONObject o=new JSONObject();
        try{for(int i=0;i<values.length;i+=2)o.put((String)values[i],values[i+1]);}catch(Exception e){throw new IllegalArgumentException(e);}
        return o;
    }
    static String friendly(String raw){
        String s=raw==null?"":raw.trim(),l=s.toLowerCase(java.util.Locale.ROOT);
        boolean vietnamese=s.matches("(?s).*[ạ-ỹà-ýăâêôơưđĐ].*");
        if(vietnamese&&!l.contains("apps script")&&!l.contains("rpc")&&!l.contains("exception")&&!l.contains("http"))return s;
        if(l.matches("(?s).*(failed to fetch|network|timeout|timed out|offline|unable to resolve|unknownhost|connect).*"))return "Không có kết nối mạng hoặc mạng quá chậm. Kiểm tra Wi-Fi/4G rồi thử lại.";
        if(l.matches("(?s).*(apps script|rpc|kết nối).*"))return "Chưa kết nối được máy chủ. Vui lòng đợi ít phút rồi mở lại ứng dụng; nếu vẫn lỗi, báo Admin.";
        if(l.matches("(?s).*(too many|quota|rate|limit).*"))return "Hệ thống đang bận. Vui lòng đợi 1–2 phút rồi thử lại.";
        if(l.matches("(?s).*(authoriz|permission|denied|401|403).*"))return "Phiên làm việc đã hết hạn. Vui lòng đăng nhập lại.";
        return "Chưa thực hiện được thao tác. Vui lòng thử lại; nếu vẫn lỗi, chụp màn hình gửi Admin."+(s.isEmpty()?"":" (Mã lỗi: "+(s.length()>80?s.substring(0,80):s)+")");
    }
    private static void put(JSONObject o,String k,Object v){try{o.put(k,v);}catch(Exception e){throw new IllegalArgumentException(e);}}
    // Be Vietnam Pro được CI tải vào assets/fonts khi build; nếu thiếu thì dùng phông hệ thống.
    private void loadFonts(){
        try{fontRegular=Typeface.createFromAsset(getAssets(),"fonts/BeVietnamPro-Regular.ttf");}catch(RuntimeException ignored){}
        try{fontBold=Typeface.createFromAsset(getAssets(),"fonts/BeVietnamPro-SemiBold.ttf");}catch(RuntimeException ignored){fontBold=Typeface.create(fontRegular,Typeface.BOLD);}
    }
    // Biển số vẽ như tấm biển số thu nhỏ: nền trắng, viền đậm, chữ in đậm.
    private final class PlateSpan extends ReplacementSpan{
        @Override public int getSize(Paint paint,CharSequence text,int start,int end,Paint.FontMetricsInt fm){
            Paint p=new Paint(paint);p.setTypeface(fontBold);p.setLetterSpacing(0.05f);
            if(fm!=null){Paint.FontMetricsInt m=paint.getFontMetricsInt();fm.ascent=m.ascent-dp(3);fm.top=m.top-dp(3);fm.descent=m.descent+dp(3);fm.bottom=m.bottom+dp(3);}
            return Math.round(p.measureText(text,start,end))+dp(16);
        }
        @Override public void draw(Canvas canvas,CharSequence text,int start,int end,float x,int top,int y,int bottom,Paint paint){
            Paint p=new Paint(paint);p.setTypeface(fontBold);p.setLetterSpacing(0.05f);
            float w=p.measureText(text,start,end);Paint.FontMetrics m=p.getFontMetrics();
            RectF box=new RectF(x+dp(1),y+m.ascent-dp(2),x+w+dp(13),y+m.descent+dp(2));
            Paint fill=new Paint(Paint.ANTI_ALIAS_FLAG);fill.setColor(Color.WHITE);canvas.drawRoundRect(box,dp(5),dp(5),fill);
            Paint stroke=new Paint(Paint.ANTI_ALIAS_FLAG);stroke.setStyle(Paint.Style.STROKE);stroke.setStrokeWidth(dp(2));stroke.setColor(INK);canvas.drawRoundRect(box,dp(5),dp(5),stroke);
            p.setColor(INK);canvas.drawText(text,start,end,x+dp(7),y,p);
        }
    }
    private CharSequence withPlate(String value){
        Matcher m=PLATE.matcher(value==null?"":value);
        if(!m.find())return value;
        // Sau khung biển số không cần dấu "·".
        if(value.startsWith(" · ",m.end()))value=value.substring(0,m.end())+"  "+value.substring(m.end()+3);
        SpannableString s=new SpannableString(value);s.setSpan(new PlateSpan(),0,m.end(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);return s;
    }
    private GradientDrawable shape(int fill,int stroke,int radius){GradientDrawable g=new GradientDrawable();g.setColor(fill);g.setCornerRadius(dp(radius));if(stroke!=0)g.setStroke(dp(1),stroke);return g;}
    private Button secondary(Button b){b.setBackground(shape(Color.WHITE,LINE,10));b.setTextColor(INK);return b;}
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private TextView text(LinearLayout parent,String value,int size,boolean bold){
        TextView t=new TextView(this);t.setText(value);t.setTextSize(Math.max(size+1,16));t.setTextColor(INK);
        t.setTypeface(bold?fontBold:fontRegular);
        t.setPadding(dp(4),dp(7),dp(4),dp(7));parent.addView(t);return t;
    }
    private LinearLayout column(LinearLayout parent){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);parent.addView(l);return l;}
    private Button button(LinearLayout parent,String label,Runnable action){
        Button b=new Button(this);b.setText(label);b.setAllCaps(false);b.setTextSize(17);b.setMinHeight(dp(52));
        b.setTypeface(fontBold);b.setTextColor(Color.WHITE);b.setBackground(shape(BLUE,0,10));b.setStateListAnimator(null);b.setElevation(0);
        LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-1,-2);bp.setMargins(0,dp(5),0,dp(5));b.setLayoutParams(bp);
        // Nút xóa: viền đỏ; nút phụ (ngày, đóng, quay lại…): nền trắng viền xám; còn lại là nút chính màu xanh.
        String l=label.toLowerCase(Locale.ROOT);
        if((l.startsWith("xóa")||l.startsWith("bỏ")||l.startsWith("thoát"))&&!l.startsWith("bỏ lọc")){b.setBackground(shape(Color.WHITE,Color.rgb(241,205,201),10));b.setTextColor(RED);}
        else if(l.startsWith("chọn ngày")||l.matches("[0-9]{2}/[0-9]{2}/[0-9]{4}.*")||l.startsWith("đóng")||l.startsWith("hủy")||l.startsWith("quay lại")||l.startsWith("hiện")||l.startsWith("ẩn")||l.startsWith("bỏ lọc")||l.startsWith("lọc")||l.startsWith("bàn giao xe")||l.startsWith("người dùng")||l.startsWith("xuất")||l.startsWith("đăng xuất")||l.startsWith("đổi mật khẩu")||l.startsWith("sao lưu")||l.startsWith("sửa tên")||l.startsWith("bật đăng nhập")||l.startsWith("tắt đăng nhập"))secondary(b);
        b.setOnClickListener(v->{if(!busy)action.run();});parent.addView(b);return b;
    }
    private void shell(String title){
        homeScreen=false;
        root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(PAPER);
        root.setFitsSystemWindows(true);setContentView(root);
        if(engine!=null)engine.attachTo(root);
        // Thanh đầu trang: nền trắng, tên màn hình, dòng phụ, trạng thái đồng bộ; nút thao tác nhỏ bên phải.
        header=new LinearLayout(this);header.setOrientation(LinearLayout.VERTICAL);
        header.setBackgroundColor(Color.WHITE);header.setElevation(dp(2));header.setPadding(dp(16),dp(12),dp(16),dp(10));root.addView(header,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout titles=new LinearLayout(this);titles.setOrientation(LinearLayout.VERTICAL);header.addView(titles,new LinearLayout.LayoutParams(-1,-2));
        TextView heading=text(titles,title,20,true);heading.setPadding(0,0,0,0);heading.setTextSize(20);
        headerSubtitle=text(titles,"",14,false);headerSubtitle.setTextSize(14);headerSubtitle.setTextColor(MUTED);headerSubtitle.setPadding(0,dp(1),0,0);headerSubtitle.setVisibility(View.GONE);
        status=text(titles,busy?"Đang xử lý…":ready?"Sẵn sàng":"Đang khởi động…",12,false);status.setTextColor(MUTED);status.setTextSize(13);status.setPadding(0,dp(2),0,0);
        headerActions=new LinearLayout(this);headerActions.setOrientation(LinearLayout.HORIZONTAL);headerActions.setPadding(0,dp(8),0,0);headerActions.setVisibility(View.GONE);header.addView(headerActions,new LinearLayout.LayoutParams(-1,-2));
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(dp(14),dp(10),dp(14),dp(24));scroll.addView(body);
    }
    private Button headerButton(String label,Runnable action){
        Button b=button(headerActions,label,action);secondary(b);b.setTextSize(13);b.setMinHeight(dp(40));b.setMinimumHeight(dp(40));b.setMinWidth(0);b.setMinimumWidth(0);b.setPadding(dp(2),0,dp(2),0);b.setLineSpacing(0,0.9f);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(40),1);lp.setMargins(headerActions.getChildCount()==1?0:dp(6),0,0,0);b.setLayoutParams(lp);headerActions.setVisibility(View.VISIBLE);return b;
    }
    private TextView section(String title){
        TextView s=text(body,title,17,true);s.setTextSize(17);s.setPadding(dp(2),dp(18),dp(2),dp(6));return s;
    }
    private TextView chip(LinearLayout parent,String value,int fg,int bg){
        TextView c=new TextView(this);c.setText(value);c.setTextSize(13);c.setTypeface(fontBold);c.setTextColor(fg);c.setBackground(shape(bg,0,99));c.setPadding(dp(10),dp(3),dp(10),dp(4));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-2);lp.setMargins(0,dp(6),0,dp(2));parent.addView(c,lp);return c;
    }
    private static String roleName(String role){return "admin".equals(role)?"Admin":"viewer".equals(role)?"Admin chỉ xem":"Người quản lý/lái xe";}
    /** Thẻ danh sách: tiêu đề (biển số dạng khung) bên trái, số tiền bên phải, nhãn trạng thái và dòng mô tả bên dưới. */
    private LinearLayout item(String title,String trailing,String chipText,int chipFg,int chipBg,String meta,Runnable action,int accent,int background){
        LinearLayout l=column(body);l.setPadding(dp(14),dp(12),dp(14),dp(12));l.setBackground(shape(background,accent==BLUE?LINE:accent,12));l.setElevation(0);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,dp(5),0,dp(5));l.setLayoutParams(p);
        LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);row.setGravity(Gravity.CENTER_VERTICAL);l.addView(row,new LinearLayout.LayoutParams(-1,-2));
        TextView head=new TextView(this);head.setText(withPlate(title));head.setTextSize(16);head.setTypeface(fontBold);head.setTextColor(accent==BLUE?INK:accent);head.setLineSpacing(dp(4),1f);row.addView(head,new LinearLayout.LayoutParams(0,-2,1));
        if(trailing!=null&&!trailing.isEmpty()){TextView amount=new TextView(this);amount.setText(trailing);amount.setTextSize(17);amount.setTypeface(fontBold);amount.setTextColor(INK);amount.setGravity(Gravity.END);amount.setPadding(dp(10),0,0,0);row.addView(amount,new LinearLayout.LayoutParams(-2,-2));}
        if(chipText!=null&&!chipText.isEmpty())chip(l,chipText,chipFg,chipBg);
        if(meta!=null&&!meta.trim().isEmpty()){TextView sub=new TextView(this);sub.setText(meta.trim());sub.setTextSize(14);sub.setTypeface(fontRegular);sub.setTextColor(Color.rgb(59,81,102));sub.setLineSpacing(dp(2),1f);sub.setPadding(0,dp(6),0,0);l.addView(sub);}
        String description=title+(trailing==null?"":" · "+trailing)+(chipText==null?"":". "+chipText)+(meta==null?"":". "+meta);
        l.setContentDescription(description+(action==null?"":". Nhấn để xem."));
        if(action!=null){l.setClickable(true);l.setFocusable(true);l.setOnClickListener(v->{if(!busy)action.run();});}
        return l;
    }
    private LinearLayout card(String heading,String detail,Runnable action){
        return card(heading,detail,action,BLUE,Color.WHITE);
    }
    private LinearLayout card(String heading,String detail,Runnable action,int accent,int background){
        LinearLayout l=column(body);l.setPadding(dp(12),dp(8),dp(12),dp(8));
        l.setPadding(dp(14),dp(10),dp(14),dp(10));GradientDrawable bg=shape(background,accent==BLUE?LINE:accent,12);l.setBackground(bg);l.setElevation(0);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,dp(5),0,dp(5));l.setLayoutParams(p);
        TextView title=text(l,heading,17,true);title.setText(withPlate(heading));title.setTextColor(accent==BLUE?INK:accent);title.setLineSpacing(dp(4),1f);TextView sub=text(l,detail,14,false);sub.setTextColor(Color.rgb(59,81,102));
        if(action!=null){l.setOnClickListener(v->{if(!busy)action.run();});l.setFocusable(true);l.setContentDescription(heading+". "+detail+". Nhấn để xem.");}
        return l;
    }
    private void message(String value){if(!isFinishing())new AlertDialog.Builder(this).setTitle("Sổ Xe Tổ Chức").setMessage(friendly(value)).setPositiveButton("Đóng",null).show();}
    private void progress(boolean value){progress(value,"Đang xử lý, vui lòng chờ…");}
    private void progress(boolean value,String message){busy=value;if(status!=null)status.setText(value?message:"Sẵn sàng");}
    private void login(){
        state=null;presentation=null;
        shell("Đăng nhập Sổ Xe Tổ Chức");
        LinearLayout brand=new LinearLayout(this);brand.setOrientation(LinearLayout.HORIZONTAL);brand.setGravity(Gravity.CENTER_VERTICAL);brand.setPadding(0,dp(14),0,dp(10));body.addView(brand);
        ImageView logo=new ImageView(this);Drawable car=getDrawable(R.drawable.ic_nav_cars);if(car!=null){car=car.mutate();car.setTint(Color.WHITE);logo.setImageDrawable(car);}
        logo.setBackground(shape(BLUE,0,14));logo.setPadding(dp(12),dp(12),dp(12),dp(12));brand.addView(logo,new LinearLayout.LayoutParams(dp(52),dp(52)));
        LinearLayout brandText=new LinearLayout(this);brandText.setOrientation(LinearLayout.VERTICAL);brandText.setPadding(dp(12),0,0,0);brand.addView(brandText);
        TextView appName=text(brandText,"Sổ Xe Tổ Chức",19,true);appName.setPadding(0,0,0,0);TextView tagline=text(brandText,"Quản lý xe và chi phí dùng chung",14,false);tagline.setTextSize(14);tagline.setTextColor(MUTED);tagline.setPadding(0,0,0,0);
        String pendingName=loginAttempt!=null&&loginAttempt.pending?loginAttempt.username:remembered.exists()?remembered.username():prefs.getString("lastUsername","");
        String pendingPassword=loginAttempt!=null&&loginAttempt.pending?loginAttempt.password:"";
        Form f=new Form();f.input("username","Tên đăng nhập",pendingName,false);f.password("password","Mật khẩu",pendingPassword);
        CheckBox remember=new CheckBox(this);remember.setText("Ghi nhớ đăng nhập trên máy này");remember.setChecked(rememberChoice);remember.setTextSize(16);remember.setTypeface(fontRegular);remember.setTextColor(INK);
        remember.setButtonTintList(ColorStateList.valueOf(BLUE));remember.setPadding(dp(4),dp(10),0,dp(10));remember.setOnCheckedChangeListener((v,on)->rememberChoice=on);
        LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,-2);rp.setMargins(0,dp(6),0,dp(2));body.addView(remember,rp);
        button(body,"Đăng nhập",()->doLogin(f.string("username"),f.string("password")));
        if(vault.exists()&&vault.available())button(body,"Đăng nhập bằng vân tay",()->vault.authenticate(null,(credentials,error)->{
            if(error!=null){message(error);return;}
            doLogin(credentials.optString("username"),credentials.optString("password"));
        }));
        text(body,"Đăng nhập bằng tài khoản do Admin cấp. Không cần tài khoản Google trên thiết bị.",14,false);
    }
    private void doLogin(String username,String password){
        if(engine==null||!ready){message("Ứng dụng đang kiểm tra cấu hình máy chủ. Hãy thử lại sau vài giây.");return;}
        if(username.trim().isEmpty()||password.isEmpty()){message("Nhập tên đăng nhập và mật khẩu.");return;}
        loginName=username.trim();loginPassword=password;
        loginAttempt.begin(loginName,loginPassword,false);
        progress(true,"Đang đăng nhập và đồng bộ dữ liệu…");engine.call("login",obj("username",loginName,"password",loginPassword),(result,error)->{
            progress(false);
            if(error!=null){loginAttempt.clear();loginPassword="";if(autoLoginRunning){autoLoginRunning=false;if(error.contains("không đúng"))remembered.clear();login();}message(error);return;}
            autoLoginRunning=false;
            loginAttempt.finish();
            prefs.edit().putString("lastUsername",loginName).apply();
            if(rememberChoice)remembered.save(loginName,loginPassword);else remembered.clear();
            if(result.optBoolean("mustChange")){changePassword(true);return;}
            accept(result);render();
        });
    }
    private boolean autoLoginRunning;
    /** Mở app: nếu đã ghi nhớ đăng nhập thì tự đăng nhập bằng mật khẩu đã lưu (giải mã bằng Android Keystore). */
    private void autoLogin(){
        if(autoLoginTried||state!=null||busy||!ready||!remembered.exists()||(loginAttempt!=null&&loginAttempt.pending))return;
        autoLoginTried=true;String password=remembered.password();if(password.isEmpty())return;
        autoLoginRunning=true;rememberChoice=true;handler.post(()->{if(!busy&&state==null)doLogin(remembered.username(),password);else autoLoginRunning=false;});
    }
    private void resumePendingLogin(){
        if(loginAttempt==null||!loginAttempt.pending||loginAttempt.password.isEmpty()||state!=null||!ready)return;
        loginName=loginAttempt.username;loginPassword=loginAttempt.password;
        handler.post(()->{if(!busy&&state==null)doLogin(loginName,loginPassword);});
    }
    private String processingText(String action){
        if("export".equals(action))return "Đang sao lưu giao dịch và tệp đính kèm…";
        if("inspectBackup".equals(action))return "Đang kiểm tra bản sao lưu…";
        if("restoreBackup".equals(action))return "Đang phục hồi dữ liệu và tệp đính kèm…";
        if("attachment".equals(action))return "Đang tải tệp đính kèm…";
        return "Đang xử lý, vui lòng chờ…";
    }
    private void operation(String action,JSONObject args,Consumer<JSONObject> next,boolean interactive){
        if(busy)return;
        if(!ready){message("Đang khởi động bộ xử lý. Hãy thử lại sau vài giây.");return;}
        progress(true,processingText(action));engine.call(action,args,(result,error)->{
            progress(false);if(error!=null){if(error.contains("Phiên đăng nhập")){state=presentation=null;loginPassword="";login();}if(interactive)message(error);else if(status!=null)status.setText("Chưa đồng bộ: "+friendly(error));return;}
            accept(result);next.accept(result);
            if(interactive&&result.optJSONArray("warnings")!=null&&result.optJSONArray("warnings").length()>0)message(result.optJSONArray("warnings").toString());
        });
    }
    private void accept(JSONObject result){if(result!=null&&result.optJSONObject("data")!=null){state=result.optJSONObject("data");presentation=result;}}
    private boolean admin(){return state!=null&&"admin".equals(me("role"));}
    private boolean editable(JSONObject record){return admin()||!"viewer".equals(me("role"))&&me("id").equals(record.optString("enteredBy"))&&(record.has("category")&&(record.optBoolean("onBehalf")||!record.optString("enteredBy").equals(record.optString("enteredFor")))||me("id").equals(find("carChoices",record.optString("carId")).optString("assignedUserId")));}
    private String me(String field){return state.optJSONObject("me").optString(field);}
    private JSONArray list(String key){return state.optJSONArray(key)==null?new JSONArray():state.optJSONArray(key);}
    private JSONArray drivers(){JSONArray a=new JSONArray();for(int i=0;i<list("users").length();i++){JSONObject u=list("users").optJSONObject(i);if("driver".equals(u.optString("role")))a.put(u);}return a;}
    private JSONObject find(String key,String id){JSONArray a=list(key);for(int i=0;i<a.length();i++)if(id.equals(a.optJSONObject(i).optString("id")))return a.optJSONObject(i);return obj();}
    private String person(String id){return find("users",id).optString("name","—");}
    private String car(String id){return find("carChoices",id).optString("plate","—");}
    private static String money(double value){return NumberFormat.getNumberInstance(new Locale("vi","VN")).format(value);}
    private static String date(String v){return v.length()>=10?v.substring(8,10)+"/"+v.substring(5,7)+"/"+v.substring(0,4):v;}
    private static final String[] CATEGORY_KEYS={"fuel","charge","battery_rental","maintenance","major_maintenance","parts","insurance","inspection","road_fee","other"};
    private static final String[] CATEGORY_NAMES={"Tiền xăng","Sạc xe","Thuê pin","Bảo dưỡng","Bảo dưỡng cấp lớn","Phụ tùng","Bảo hiểm TNDS","Đăng kiểm","Phí đường bộ","Khác"};
    private static String category(String key){for(int i=0;i<CATEGORY_KEYS.length;i++)if(CATEGORY_KEYS[i].equals(key))return CATEGORY_NAMES[i];return key;}
    private static int categoryAccent(String key){switch(key){case "insurance":return TEAL;case "inspection":return ORANGE;case "road_fee":return PURPLE;case "maintenance":case "major_maintenance":case "parts":return GREEN;default:return BLUE;}}
    private static int reminderBackground(String level){if("expired".equals(level)||"due".equals(level))return Color.rgb(255,240,239);if("warning".equals(level))return Color.rgb(255,248,233);return Color.WHITE;}
    private void render(){
        if(state==null){login();return;}
        shell(state.optJSONObject("organization").optString("name"));
        headerSubtitle.setText(me("name")+" · "+roleName(me("role")));headerSubtitle.setVisibility(View.VISIBLE);
        headerButton("Đồng bộ",()->operation("read",obj(),r->render(),true));headerButton("Cài đặt",this::account);headerButton("Đăng xuất",this::confirmLogout);headerButton("Thoát",this::confirmExit).setTextColor(RED);
        TextView pageTitle=text(body,page,22,true);pageTitle.setTextSize(22);pageTitle.setPadding(dp(2),dp(6),dp(2),dp(4));
        switch(page){case "Xe":cars();break;case "Chi phí":transactions();break;case "Báo cáo":reports();break;default:overview();}
        LinearLayout nav=new LinearLayout(this);nav.setGravity(Gravity.CENTER);root.addView(nav);
        GradientDrawable navBg=new GradientDrawable();navBg.setColor(Color.WHITE);nav.setBackground(navBg);nav.setElevation(dp(6));nav.setPadding(0,dp(4),0,dp(4));
        
        String[] navNames={"Tổng quan","Xe","Chi phí","Báo cáo"};int[] navIcons={R.drawable.ic_nav_overview,R.drawable.ic_nav_cars,R.drawable.ic_nav_transactions,R.drawable.ic_nav_reports};
        for(int i=0;i<navNames.length;i++){String name=navNames[i];boolean active=page.equals(name);Button b=button(nav,name,()->{page=name;render();});
            b.setTextSize(13);b.setBackground(shape(active?TINT:Color.WHITE,0,10));b.setTextColor(active?PRIMARY_DARK:MUTED);b.setPadding(0,dp(6),0,dp(4));
            Drawable icon=getDrawable(navIcons[i]);if(icon!=null){icon=icon.mutate();icon.setTintList(ColorStateList.valueOf(active?BLUE:MUTED));b.setCompoundDrawablesWithIntrinsicBounds(null,icon,null,null);b.setCompoundDrawablePadding(dp(2));}
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(62),1);lp.setMargins(dp(3),0,dp(3),0);b.setLayoutParams(lp);if(active)b.setContentDescription(name+", đang mở");}
        homeScreen=true;
        if(state.optInt("pending")>0)status.setText(state.optInt("pending")+" giao dịch đang chờ Admin đồng bộ");
    }
    private void overview(){
        double total=0;for(int i=0;i<list("transactions").length();i++)total+=list("transactions").optJSONObject(i).optDouble("amount");
        // Ô nổi bật: tổng chi phí trong phạm vi được xem.
        LinearLayout hero=column(body);hero.setBackground(shape(BLUE,0,14));hero.setPadding(dp(18),dp(16),dp(18),dp(16));
        LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(-1,-2);hp.setMargins(0,dp(6),0,dp(4));hero.setLayoutParams(hp);
        TextView heroLabel=text(hero,"Tổng chi phí",14,false);heroLabel.setTextSize(14);heroLabel.setTextColor(Color.rgb(207,230,226));heroLabel.setPadding(0,0,0,0);
        TextView heroValue=text(hero,money(total)+" ₫",30,true);heroValue.setTextSize(30);heroValue.setTextColor(Color.WHITE);heroValue.setPadding(0,dp(2),0,dp(2));
        TextView heroNote=text(hero,list("cars").length()+" xe · "+list("transactions").length()+" giao dịch",14,false);heroNote.setTextSize(14);heroNote.setTextColor(Color.rgb(207,230,226));heroNote.setPadding(0,0,0,0);
        section("Xe đang và đã quản lý");for(int i=0;i<list("cars").length();i++){JSONObject c=list("cars").optJSONObject(i);String assigned=find("carChoices",c.optString("id")).optString("assignedUserId");boolean managed=admin()||assigned.equals(me("id"));LinearLayout vehicle=item(c.optString("plate")+" · "+c.optString("name"),money(c.optDouble("odo"))+" km",admin()?null:managed?"Đang quản lý":"Đã bàn giao",managed?PRIMARY_DARK:MUTED,managed?TINT:Color.rgb(237,241,244),admin()?"Quản lý/Lái xe: "+person(assigned):null,()->viewCar(c),BLUE,managed?Color.WHITE:Color.rgb(247,249,250));if(!managed)vehicle.setAlpha(0.75f);}
        section("Cảnh báo đến hạn");JSONArray reminders=presentation.optJSONArray("reminders");int count=0;
        if(reminders!=null)for(int i=0;i<reminders.length();i++){
            JSONObject r=reminders.optJSONObject(i);if("valid".equals(r.optString("level")))continue;
            JSONObject t=r.optJSONObject("transaction"),c=r.optJSONObject("car");count++;
            String level=r.optString("level"),statusText="warning".equals(level)?"Sắp đến hạn":"due".equals(level)?"Đến hạn":"Đã quá hạn";boolean late=!"warning".equals(level);
            item(c.optString("plate")+" · "+category(t.optString("category")),null,statusText,late?RED:Color.rgb(154,91,0),late?Color.rgb(255,240,239):Color.rgb(255,244,222),"Đến hạn: "+date(r.optString("dueDate"))+(r.isNull("leftKm")?"":" · Còn "+money(r.optDouble("leftKm"))+" km")+"\nQuản lý/Lái xe: "+person(find("carChoices",c.optString("id")).optString("assignedUserId")),()->viewReminder(r),BLUE,Color.WHITE);
        }
        if(count==0){TextView none=text(body,"Không có mục nào sắp đến hạn.",14,false);none.setTextSize(14);none.setTextColor(MUTED);}
        section("Giao dịch gần đây");List<JSONObject> recent=sortedTransactions();for(int i=0;i<Math.min(8,recent.size());i++)transactionCard(recent.get(i));
    }
    private List<JSONObject> sortedTransactions(){
        List<JSONObject> rows=new ArrayList<>();
        for(int i=0;i<list("transactions").length();i++){
            JSONObject t=list("transactions").optJSONObject(i);String d=t.optString("date");
            if(!filterCar.isEmpty()&&!filterCar.equals(t.optString("carId"))||!filterCategory.isEmpty()&&!filterCategory.equals(t.optString("category"))||!filterFrom.isEmpty()&&d.compareTo(filterFrom)<0||!filterTo.isEmpty()&&d.compareTo(filterTo)>0)continue;
            rows.add(t);
        }
        rows.sort((a,b)->b.optString("date").compareTo(a.optString("date")));return rows;
    }
    private void transactionCard(JSONObject t){
        String description=t.optString("description").trim();
        item(car(t.optString("carId"))+" · "+category(t.optString("category")),money(t.optDouble("amount"))+" ₫",t.optBoolean("onBehalf")?"Nhập hộ "+person(t.optString("enteredFor")):null,Color.rgb(137,85,12),Color.rgb(255,244,223),
            date(t.optString("date"))+" · "+person(t.optString("enteredBy"))+"\n"+(description.isEmpty()?"":description+" · ")+"ODO "+money(t.optDouble("odo"))+" km",()->viewTransaction(t),BLUE,Color.WHITE);
    }
    private void cars(){
        if(admin()){button(body,"+ Thêm xe",()->editCar(obj()));button(body,"Người dùng",this::users);}
        button(body,"Bàn giao xe",this::handovers);section("Danh sách xe");
        if(list("cars").length()==0)text(body,"Chưa có xe trong phạm vi được xem.",15,false);
        for(int i=0;i<list("cars").length();i++){JSONObject c=list("cars").optJSONObject(i);String assigned=find("carChoices",c.optString("id")).optString("assignedUserId"),detail="Quản lý/Lái xe: "+person(assigned)+"\nODO "+money(c.optDouble("odo"))+" km";boolean managed=admin()||assigned.equals(me("id"));JSONObject event=latestManagementEvent(c.optString("id"),managed?"toUserId":"fromUserId");if(!admin()&&managed){detail+="\nĐANG QUẢN LÝ";if(event!=null&&"handover".equals(event.optString("kind")))detail+=" · Nhận bàn giao "+localTime(event.optString("at"))+" từ "+person(event.optString("fromUserId"));}else if(!admin()){detail+="\nĐÃ BÀN GIAO"+(event==null?" · chỉ xem thông tin xe và giao dịch do bạn nhập.":" · "+localTime(event.optString("at"))+" · Người nhận gần nhất: "+person(event.optString("toUserId")));}
            String chipText=admin()?null:managed?"Đang quản lý":"Đã bàn giao";detail=detail.replace("\nĐANG QUẢN LÝ · ","\n").replace("\nĐANG QUẢN LÝ","").replace("\nĐÃ BÀN GIAO · ","\n").replace("\nĐÃ BÀN GIAO","");
            LinearLayout vehicle=item(c.optString("plate")+" · "+c.optString("name"),null,chipText,managed?PRIMARY_DARK:MUTED,managed?TINT:Color.rgb(237,241,244),detail,()->viewCar(c),BLUE,managed?Color.WHITE:Color.rgb(247,249,250));if(!managed)vehicle.setAlpha(0.75f);
        }
    }
    private JSONObject latestManagementEvent(String carId,String personKey){
        JSONArray events=state==null?null:state.optJSONArray("carManagementEvents");JSONObject latest=null;if(events==null)return null;
        for(int i=0;i<events.length();i++){JSONObject event=events.optJSONObject(i);if(event==null||!carId.equals(event.optString("carId"))||!me("id").equals(event.optString(personKey)))continue;if(latest==null||event.optString("at").compareTo(latest.optString("at"))>0)latest=event;}
        return latest;
    }
    private void viewCar(JSONObject c){
        shell(c.optString("plate"));text(body,c.optString("name")+"\nNăm: "+c.optString("year")+"\nODO: "+money(c.optDouble("odo")),17,false);
        if(admin()){
            button(body,"Sửa xe",()->editCar(c));button(body,"Phân công xe",()->assign(c));
            button(body,"Xóa xe",()->{
                shell("Xác nhận xóa xe");Form f=new Form();text(body,"Xóa xe và giao dịch liên quan. Nhập biển số "+c.optString("plate")+" để xác nhận.",15,false);
                f.input("confirmation","Biển số xác nhận","",false);button(body,"Xóa",()->operation("deleteCar",obj("id",c.optString("id"),"version",c.optInt("version"),"confirmation",f.string("confirmation"),"operationId",f.operationId),r->render(),true));button(body,"Hủy",this::render);
            });
        }
        JSONArray reminders=presentation.optJSONArray("reminders");
        if(reminders!=null)for(int i=0;i<reminders.length();i++){JSONObject r=reminders.optJSONObject(i);if(r.optJSONObject("car").optString("id").equals(c.optString("id"))){JSONObject t=r.optJSONObject("transaction");String level=r.optString("level"),statusText="warning".equals(level)?"SẮP ĐẾN HẠN":"due".equals(level)?"ĐẾN HẠN":"expired".equals(level)?"ĐÃ QUÁ HẠN":"CÒN HIỆU LỰC";card(category(t.optString("category")),statusText+" · "+date(r.optString("dueDate"))+"\nQuản lý/Lái xe: "+person(find("carChoices",c.optString("id")).optString("assignedUserId")),()->viewReminder(r),categoryAccent(t.optString("category")),reminderBackground(level));}}
        attachments(c,"carId");button(body,"Quay lại",this::render);
    }
    private void viewReminder(JSONObject reminder){
        JSONObject warning=reminder.optJSONObject("transaction"),visible=find("transactions",warning.optString("id"));if(visible.has("id")){viewTransaction(visible);return;}
        shell("Cảnh báo · "+car(warning.optString("carId")));text(body,category(warning.optString("category")),22,true);
        String due=reminder.optString("dueDate"),detail=(due.isEmpty()?"Theo ODO":"Đến hạn: "+date(due));if(!reminder.isNull("dueOdo"))detail+="\nODO đến hạn: "+money(reminder.optDouble("dueOdo"))+" km";
        text(body,detail+"\n"+warning.optString("description")+(warning.optString("insuranceProvider").isEmpty()?"":"\nĐơn vị: "+warning.optString("insuranceProvider"))+(warning.optString("insurancePolicy").isEmpty()?"":"\nSố hợp đồng: "+warning.optString("insurancePolicy")),17,false);button(body,"Quay lại",this::render);
    }
    private void editCar(JSONObject old){
        shell(old.has("id")?"Sửa xe":"Thêm xe");Form f=new Form();
        f.input("plate","Biển số",old.optString("plate"),false);f.input("name","Tên xe",old.optString("name"),false);
        f.input("year","Năm sản xuất",old.optString("year"),true);f.number("odo","ODO (km)",old.optDouble("odo"));f.moneyFormatting("odo");
        f.options("powerType","Loại xe",new String[]{"fuel","electric","hybrid"},new String[]{"Xăng/dầu","Điện","Điện–xăng"},old.optString("powerType","fuel"));
        f.attachments(old);button(body,"Lưu xe",()->operation("saveCar",f.values(old,"odo"),r->render(),true));button(body,"Hủy",this::render);
    }
    private void assign(JSONObject c){
        shell("Phân công "+c.optString("plate"));Form f=new Form();f.select("userId","Người quản lý/lái xe",drivers(),"name",find("carChoices",c.optString("id")).optString("assignedUserId"),true);
        button(body,"Lưu phân công",()->operation("assign",obj("carId",c.optString("id"),"userId",f.string("userId"),"operationId",f.operationId),r->render(),true));button(body,"Hủy",this::render);
    }
    private void transactions(){
        if(!"viewer".equals(me("role")))button(body,"+ Nhập chi phí",()->editTransaction(obj()));
        button(body,"Lọc giao dịch",this::filters);
        List<JSONObject> rows=sortedTransactions();double sum=0;for(JSONObject t:rows)sum+=t.optDouble("amount");section(rows.size()+" giao dịch · "+money(sum)+" ₫");for(JSONObject t:rows)transactionCard(t);
    }
    private void filters(){
        shell("Lọc chi phí");Form f=new Form();f.select("carId","Xe",list("cars"),"plate",filterCar,true);
        String[] keys=new String[CATEGORY_KEYS.length+1],labels=new String[keys.length];keys[0]="";labels[0]="Tất cả";System.arraycopy(CATEGORY_KEYS,0,keys,1,CATEGORY_KEYS.length);System.arraycopy(CATEGORY_NAMES,0,labels,1,CATEGORY_NAMES.length);
        f.options("category","Loại chi phí",keys,labels,filterCategory);f.date("from","Từ ngày",filterFrom,true);f.date("to","Đến ngày",filterTo,true);
        button(body,"Áp dụng",()->{filterCar=f.string("carId");filterCategory=f.string("category");filterFrom=f.string("from");filterTo=f.string("to");render();});
        button(body,"Bỏ lọc",()->{filterCar=filterCategory=filterFrom=filterTo="";render();});button(body,"Hủy",this::render);
    }
    private void viewTransaction(JSONObject t){
        shell(category(t.optString("category"))+" · "+car(t.optString("carId")));text(body,money(t.optDouble("amount"))+" ₫",29,true);
        text(body,date(t.optString("date"))+" · ODO "+money(t.optDouble("odo"))+" km\n"+t.optString("description")+"\nNgười nhập: "+person(t.optString("enteredBy"))+(t.optBoolean("onBehalf")?"\nNhập hộ: "+person(t.optString("enteredFor")):""),17,false);
        for(String k:new String[]{"liters","fuelPrice","batteryFrom","batteryTo","repeatKm","repeatMonths"})if(t.optDouble(k)>0)text(body,fieldLabel(k)+": "+money(t.optDouble(k)),15,false);
        for(String k:new String[]{"insuranceProvider","insurancePolicy","insuranceStart","insuranceExpiry","note"})if(!t.optString(k).isEmpty())text(body,fieldLabel(k)+": "+(k.equals("insuranceStart")||k.equals("insuranceExpiry")?date(t.optString(k)):t.optString(k)),15,false);
        attachments(t,"transactionId");if(editable(t)){button(body,"Sửa giao dịch",()->editTransaction(t));button(body,"Xóa giao dịch",()->confirmDelete("deleteTransaction",t));}button(body,"Quay lại",this::render);
    }
    private static String fieldLabel(String k){
        switch(k){
            case "liters":return "Số lít";case "fuelPrice":return "Đơn giá xăng";case "batteryFrom":return "Pin trước sạc (%)";case "batteryTo":return "Pin sau sạc (%)";
            case "repeatKm":return "Chu kỳ (km)";case "repeatMonths":return "Chu kỳ (tháng)";case "insuranceProvider":return "Đơn vị";case "insurancePolicy":return "Số hợp đồng";
            case "insuranceStart":return "Ngày hiệu lực";case "insuranceExpiry":return "Ngày hết hạn";default:return "Ghi chú";
        }
    }
    private void editTransaction(JSONObject old){
        shell(old.has("id")?"Sửa giao dịch":"Nhập chi phí");Form f=new Form();JSONArray choices=new JSONArray();for(int i=0;i<list("carChoices").length();i++){JSONObject c=list("carChoices").optJSONObject(i);if(admin()||old.optString("carId").equals(c.optString("id"))||!c.optString("assignedUserId").isEmpty())choices.put(c);}String selected=old.optString("carId");
        if(selected.isEmpty())for(int i=0;i<choices.length();i++)if(me("id").equals(choices.optJSONObject(i).optString("assignedUserId"))){selected=choices.optJSONObject(i).optString("id");break;}
        f.select("carId","Xe",choices,"plate",selected,false);
        CheckBox behalf=new CheckBox(this);behalf.setText("Nhập hộ cho xe của người dùng khác");behalf.setChecked(old.optBoolean("onBehalf"));body.addView(behalf);f.checks.put("onBehalf",behalf);
        f.select("enteredFor","Người được ghi nhận",list("users"),"name",old.optString("enteredFor",me("id")),false);f.views.get("enteredFor").setEnabled(behalf.isChecked()||admin());
        if("driver".equals(me("role"))){behalf.setEnabled(false);f.views.get("enteredFor").setEnabled(false);if(old.has("id"))f.views.get("carId").setEnabled(false);else ((Spinner)f.views.get("carId")).setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> p,View v,int pos,long id){String owner=find("carChoices",f.string("carId")).optString("assignedUserId"),target=owner.isEmpty()?me("id"):owner;behalf.setChecked(!target.equals(me("id")));f.setChoice("enteredFor",target);}public void onNothingSelected(AdapterView<?> p){}});}
        f.options("category","Loại chi phí",CATEGORY_KEYS,CATEGORY_NAMES,old.optString("category","fuel"));f.date("date","Ngày giao dịch",old.optString("date",today()),false);
        f.number("amount","Tổng số tiền (₫)",old.optDouble("amount"));f.moneyFormatting("amount");f.number("odo","ODO (km)",old.optDouble("odo"));f.moneyFormatting("odo");f.input("description","Nội dung",old.optString("description"),false);
        for(String k:new String[]{"fuelPrice","liters","batteryFrom","batteryTo","repeatKm","repeatMonths"})f.number(k,fieldLabel(k),old.optDouble(k));f.moneyFormatting("repeatKm");f.fuelCalculation();
        f.input("insuranceProvider","Đơn vị",old.optString("insuranceProvider"),false);f.input("insurancePolicy","Số hợp đồng",old.optString("insurancePolicy"),false);
        f.date("insuranceStart","Ngày hiệu lực",old.optString("insuranceStart"),true);f.date("insuranceExpiry","Ngày hết hạn",old.optString("insuranceExpiry"),true);f.input("note","Ghi chú",old.optString("note"),false);f.categoryVisibility();f.attachments(old);
        button(body,"Lưu giao dịch",()->operation("saveTransaction",f.values(old,"amount","odo","fuelPrice","liters","batteryFrom","batteryTo","repeatKm","repeatMonths"),r->render(),true));button(body,"Hủy",this::render);
    }
    private void confirmDelete(String action,JSONObject record){
        new AlertDialog.Builder(this).setTitle("Xác nhận xóa").setMessage("Xóa bản ghi này khỏi dữ liệu tổ chức?").setNegativeButton("Hủy",null)
            .setPositiveButton("Xóa",(d,w)->operation(action,obj("id",record.optString("id"),"version",record.optInt("version"),"operationId",UUID.randomUUID().toString()),r->render(),true)).show();
    }
    private void reports(){
        double total=0;for(JSONObject t:sortedTransactions())total+=t.optDouble("amount");section("Chi phí trong phạm vi được xem: "+money(total)+" ₫");
        JSONArray months=presentation.optJSONArray("monthly");if(months!=null)for(int i=0;i<months.length();i++){JSONObject m=months.optJSONObject(i);card(m.optString("plate")+" · "+month(m.optString("month")),"Tổng: "+money(m.optDouble("total"))+" ₫\nSố lít: "+money(m.optDouble("liters"))+(m.isNull("rate")?"":" · "+money(m.optDouble("rate"))+" L/100km"),null);}
        section("Thời gian quản lý xe");JSONArray periods=presentation.optJSONArray("periods");
        if(periods!=null)for(int i=0;i<periods.length();i++){JSONObject p=periods.optJSONObject(i);boolean ongoing=p.optBoolean("ongoing");LinearLayout row=card(person(p.optString("userId"))+" · "+car(p.optString("carId")),localTime(p.optString("from"))+" → "+(ongoing?"Đang quản lý":localTime(p.optString("to")))+"\n"+p.optString("duration"),null,ongoing?GREEN:BLUE,ongoing?Color.rgb(232,247,238):Color.WHITE);if(ongoing)for(int j=0;j<row.getChildCount();j++)if(row.getChildAt(j) instanceof TextView)((TextView)row.getChildAt(j)).setTypeface(null,Typeface.BOLD);}
        button(body,"Xuất giao dịch CSV",this::exportCsv);
        button(body,"Xuất Excel",this::excelExport);
    }
    private void users(){
        if(!admin())return;shell("Người dùng");button(body,"+ Tạo người dùng",()->editUser(obj()));
        for(int i=0;i<list("users").length();i++){JSONObject u=list("users").optJSONObject(i);card(u.optString("name")+" · "+u.optString("username"),roleName(u.optString("role"))+" · "+(u.optBoolean("active")?"Đã đăng nhập":"Chờ đổi mật khẩu lần đầu"),()->editUser(u));}
        button(body,"Quay lại",this::render);
    }
    private void editUser(JSONObject old){
        shell(old.has("id")?"Sửa người dùng":"Tạo người dùng");Form f=new Form();f.input("username","Tên đăng nhập",old.optString("username"),false);f.input("name","Họ tên",old.optString("name"),false);
        if(!old.has("id")){f.options("role","Vai trò",new String[]{"driver","viewer","admin"},new String[]{"Người quản lý/lái xe","Admin chỉ xem","Admin bổ sung"},"driver");text(body,"Mật khẩu ban đầu: 000000. Người dùng phải đổi ở lần đăng nhập đầu.",15,false);}
        else f.password("newPassword","Mật khẩu mới (để trống nếu giữ nguyên)","");
        button(body,"Lưu",()->{JSONObject args=f.values(obj());if(old.has("id")){put(args,"id",old.optString("id"));put(args,"version",old.optInt("editVersion"));}else put(args,"initialPassword","000000");operation(old.has("id")?"editUser":"createUser",args,r->users(),true);});
        if(old.has("id")&&!old.optString("id").equals(me("id")))button(body,"Xóa người dùng",()->new AlertDialog.Builder(this).setMessage("Xóa người dùng này? Tài khoản có phân công hoặc giao dịch sẽ không thể xóa.").setNegativeButton("Hủy",null).setPositiveButton("Xóa",(d,w)->operation("deleteUser",obj("id",old.optString("id"),"operationId",f.operationId),r->users(),true)).show());
        button(body,"Hủy",this::users);
    }
    private void handovers(){
        shell("Bàn giao xe");if(!"viewer".equals(me("role")))button(body,"+ Nhập bàn giao",()->editHandover(obj()));
        for(int i=0;i<list("handovers").length();i++){JSONObject h=list("handovers").optJSONObject(i);card(car(h.optString("carId"))+" · "+date(h.optString("date")),person(h.optString("fromUserId"))+" → "+person(h.optString("toUserId"))+"\nNgười nhập: "+person(h.optString("enteredBy")),()->{
            shell("Chi tiết bàn giao");text(body,person(h.optString("fromUserId"))+" → "+person(h.optString("toUserId"))+"\n"+localTime(h.optString("at"))+"\nODO "+money(h.optDouble("odo"))+"\n"+h.optString("note"),17,false);
            if(editable(h)){button(body,"Sửa",()->editHandover(h));button(body,"Xóa",()->confirmDelete("deleteHandover",h));}button(body,"Quay lại",this::handovers);
        });}button(body,"Quay lại",this::render);
    }
    private void editHandover(JSONObject old){
        shell(old.has("id")?"Sửa bàn giao":"Nhập bàn giao");Form f=new Form();f.select("carId","Xe",list("carChoices"),"plate",old.optString("carId"),false);
        f.select("fromUserId","Người giao",drivers(),"name",old.optString("fromUserId",me("id")),false);f.select("toUserId","Người nhận",drivers(),"name",old.optString("toUserId"),false);
        Calendar initial=Calendar.getInstance();try{if(old.has("at"))initial.setTime(isoFormat().parse(old.optString("at")));}catch(Exception ignored){}
        f.date("date","Ngày bàn giao",new SimpleDateFormat("yyyy-MM-dd",Locale.ROOT).format(initial.getTime()),false);f.time("time","Giờ bàn giao",initial.get(Calendar.HOUR_OF_DAY),initial.get(Calendar.MINUTE));
        f.number("odo","ODO (km)",old.optDouble("odo"));f.moneyFormatting("odo");f.input("note","Ghi chú",old.optString("note"),false);
        button(body,"Lưu bàn giao",()->{try{
            Calendar at=Calendar.getInstance();String[] d=f.string("date").split("-"),t=f.string("time").split(":");at.set(Integer.parseInt(d[0]),Integer.parseInt(d[1])-1,Integer.parseInt(d[2]),Integer.parseInt(t[0]),Integer.parseInt(t[1]),0);at.set(Calendar.MILLISECOND,0);
            JSONObject args=f.values(old,"odo");put(args,"at",isoFormat().format(at.getTime()));operation("saveHandover",args,r->handovers(),true);
        }catch(Exception e){message("Ngày giờ không hợp lệ.");}});button(body,"Hủy",this::handovers);
    }
    private static SimpleDateFormat isoFormat(){SimpleDateFormat f=new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",Locale.ROOT);f.setTimeZone(TimeZone.getTimeZone("UTC"));return f;}
    private static String month(String value){return value.length()==7?value.substring(5,7)+"/"+value.substring(0,4):value;}
    private static String localTime(String iso){try{return new SimpleDateFormat("dd/MM/yyyy HH:mm",Locale.ROOT).format(isoFormat().parse(iso));}catch(Exception e){return "";}}
    private static String today(){return new SimpleDateFormat("yyyy-MM-dd",Locale.ROOT).format(new Date());}
    @SuppressLint("MissingSuperCall")
    @Override public void onBackPressed(){
        if(busy)return;
        if(state!=null&&!homeScreen){render();return;}
        if(state!=null&&!page.equals("Tổng quan")){page="Tổng quan";render();return;}
        confirmExit();
    }
    /** Đăng xuất: kết thúc phiên và xóa tài khoản đã ghi nhớ trên máy này. */
    private void confirmLogout(){new AlertDialog.Builder(this).setTitle("Đăng xuất").setMessage(remembered.exists()?"Đăng xuất và xóa tài khoản đã ghi nhớ trên máy này? Lần sau phải nhập lại mật khẩu.":"Bạn có muốn đăng xuất không?")
        .setNegativeButton("Ở lại",null).setPositiveButton("Đăng xuất",(d,w)->logout()).show();}
    private void logout(){state=presentation=null;remembered.clear();loginAttempt.clear();loginPassword=loginName="";filterCar=filterCategory=filterFrom=filterTo="";autoLoginTried=true;engine.call("logout",obj(),(r,e)->login());}
    private void confirmExit(){new AlertDialog.Builder(this).setTitle("Thoát Sổ Xe Tổ Chức").setMessage(remembered!=null&&remembered.exists()?"Thoát khỏi chương trình? Lần mở sau sẽ tự đăng nhập.":"Bạn có muốn thoát khỏi chương trình không?").setNegativeButton("Ở lại",null).setPositiveButton("Thoát",(d,w)->finishAndRemoveTask()).show();}
    private void changePassword(boolean first){
        shell(first?"Đặt mật khẩu mới":"Đổi mật khẩu");Form f=new Form();f.password("currentPassword","Mật khẩu hiện tại",first?loginPassword:"");f.password("password","Mật khẩu mới (từ 6 ký tự)","");f.password("repeat","Nhập lại mật khẩu mới","");
        button(body,"Lưu mật khẩu",()->{if(!f.string("password").equals(f.string("repeat"))){message("Hai mật khẩu mới không trùng nhau.");return;}
            operation("changePassword",obj("currentPassword",f.string("currentPassword"),"password",f.string("password")),r->{loginPassword=f.string("password");vault.clear();if(remembered.exists())remembered.save(loginName,loginPassword);render();},true);
        });if(!first)button(body,"Hủy",this::account);
    }
    private void account(){
        shell("Cài đặt");text(body,me("name")+" · "+me("username")+"\nVai trò: "+roleName(me("role")),17,true);button(body,"Đổi mật khẩu",()->changePassword(false));
        if(vault.available()&&!loginPassword.isEmpty())button(body,"Bật đăng nhập bằng vân tay",()->vault.authenticate(obj("username",loginName,"password",loginPassword),(r,error)->{if(error!=null)message(error);else message("Đã bật đăng nhập vân tay trên thiết bị này.");}));
        if(vault.exists())button(body,"Tắt đăng nhập vân tay",()->{vault.clear();account();});
        if(admin()){button(body,"Người dùng",this::users);button(body,"Sao lưu và phục hồi",this::backup);button(body,"Sửa tên tổ chức",this::renameOrganization);button(body,"Xóa tổ chức",this::deleteOrganization);}
        button(body,"Đăng xuất",this::confirmLogout);button(body,"Thoát chương trình",this::confirmExit);button(body,"Quay lại",this::render);
    }
    private void renameOrganization(){
        shell("Sửa tổ chức");Form f=new Form();f.input("name","Tên tổ chức",state.optJSONObject("organization").optString("name"),false);
        button(body,"Lưu",()->operation("renameOrganization",f.values(obj()),r->render(),true));button(body,"Hủy",this::account);
    }
    private void deleteOrganization(){
        shell("Xóa tổ chức");Form f=new Form();String name=state.optJSONObject("organization").optString("name");
        text(body,"Xóa toàn bộ dữ liệu liên quan. Sao lưu trước khi tiếp tục. Nhập chính xác tên: "+name,17,true);f.input("confirmation","Tên tổ chức xác nhận","",false);f.password("password","Mật khẩu Admin","");
        button(body,"Xóa toàn bộ tổ chức",()->new AlertDialog.Builder(this).setTitle("Xác nhận lần cuối").setMessage("Xóa tất cả dữ liệu tổ chức "+name+"?").setNegativeButton("Hủy",null).setPositiveButton("Xóa",(d,w)->operation("deleteOrganization",f.values(obj()),r->{if(r.optBoolean("deleted")){vault.clear();loginPassword="";state=null;login();}else render();},true)).show());button(body,"Hủy",this::account);
    }
    private void backup(){
        shell("Sao lưu và phục hồi");text(body,"Bản sao lưu gồm dữ liệu, tài khoản người dùng và toàn bộ tệp đính kèm. Giữ mật khẩu sao lưu để phục hồi.",15,false);
        Form f=new Form();f.password("password","Mật khẩu sao lưu (từ 6 ký tự)","");
        button(body,"Tạo bản sao lưu",()->operation("export",obj("password",f.string("password")),r->saveDocument("So-Xe-"+today()+".json","application/json",r.optString("backup").getBytes(java.nio.charset.StandardCharsets.UTF_8)),true));
        button(body,"Chọn bản sao lưu để phục hồi",()->{attachmentPicked=null;backupPicked=this::inspectRestore;startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("application/json").addCategory(Intent.CATEGORY_OPENABLE),PICK_FILE);});
        button(body,"Quay lại",this::account);
    }
    private void inspectRestore(String content){
        shell("Kiểm tra bản sao lưu");Form f=new Form();f.password("password","Mật khẩu bản sao lưu","");
        button(body,"Kiểm tra",()->operation("inspectBackup",obj("backup",content,"password",f.string("password")),r->{
            shell("Xác nhận phục hồi");JSONObject s=r.optJSONObject("summary");text(body,s.optString("organizationName")+"\n"+s.optInt("cars")+" xe · "+s.optInt("transactions")+" giao dịch · "+s.optInt("attachments")+" tệp\nPhục hồi sẽ thay dữ liệu hiện tại.",17,true);
            int revision=state.optInt("revision");Form confirmation=new Form();confirmation.input("confirmation","Nhập tên tổ chức hiện tại","",false);confirmation.password("adminPassword","Mật khẩu Admin hiện tại","");
            button(body,"Phục hồi dữ liệu và tệp",()->new AlertDialog.Builder(this).setMessage("Thay thế dữ liệu hiện tại bằng bản sao lưu đã kiểm tra?").setNegativeButton("Hủy",null).setPositiveButton("Phục hồi",(d,w)->operation("restoreBackup",obj("backup",content,"password",f.string("password"),"adminPassword",confirmation.string("adminPassword"),"confirmation",confirmation.string("confirmation"),"expectedRevision",revision),restored->{vault.clear();loginPassword="";state=presentation=null;login();message("Đã phục hồi dữ liệu. Hãy đăng nhập lại.");},true)).show());button(body,"Hủy",this::backup);
        },true));button(body,"Hủy",this::backup);
    }
    private void attachments(JSONObject record,String recordKey){
        JSONArray files=record.optJSONArray("attachments");if(files==null)return;
        for(int i=0;i<files.length();i++){JSONObject file=files.optJSONObject(i);button(body,"Tệp: "+file.optString("name"),()->operation("attachment",obj(recordKey,record.optString("id"),"id",file.optString("id")),r->openAttachment(r.optJSONObject("file")),true));}
    }
    private void openAttachment(JSONObject file){
        io.execute(()->{try{
            File dir=new File(getCacheDir(),"attachments");if(!dir.exists()&&!dir.mkdirs())throw new IOException();
            String safe=file.optString("name","tep").replaceAll("[^\\p{L}\\p{N}._-]","_");if(safe.isEmpty())safe="tep";
            File target=new File(dir,safe);try(FileOutputStream out=new FileOutputStream(target)){out.write(android.util.Base64.decode(file.optString("base64"),android.util.Base64.DEFAULT));}
            Uri uri=FileProvider.getUriForFile(this,getPackageName()+".files",target);
            handler.post(()->{try{startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(uri,file.optString("type","application/octet-stream")).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));}catch(Exception e){message("Thiết bị chưa có ứng dụng mở loại tệp này.");}});
        }catch(Exception e){handler.post(()->message("Không mở được tệp đính kèm."));}});
    }
    private void excelExport(){
        shell("Xuất Excel");Form f=new Form();
        f.options("kind","Báo cáo",new String[]{"transactions","monthly","management"},new String[]{"Giao dịch chi tiết","Chi phí theo tháng","Thời gian quản lý xe"},"transactions");
        f.select("carId","Xe (— là tất cả)",list("carChoices"),"plate",filterCar,true);
        String[] keys=new String[CATEGORY_KEYS.length+1],labels=new String[keys.length];keys[0]="";labels[0]="Tất cả";System.arraycopy(CATEGORY_KEYS,0,keys,1,CATEGORY_KEYS.length);System.arraycopy(CATEGORY_NAMES,0,labels,1,CATEGORY_NAMES.length);
        f.options("category","Loại chi phí",keys,labels,filterCategory);
        if(!"driver".equals(me("role")))f.select("userId","Người quản lý (báo cáo thời gian)",drivers(),"name","",true);
        f.date("from","Từ ngày",filterFrom,true);f.date("to","Đến ngày",filterTo,true);
        text(body,"Xuất trong phạm vi được xem. Loại chi phí áp dụng cho báo cáo chi phí; người quản lý áp dụng cho báo cáo thời gian.",14,false);
        button(body,"Lưu Excel",()->{
            JSONObject filters=obj("carId",f.string("carId"),"category",f.string("category"),"from",f.string("from"),"to",f.string("to"),"userId","driver".equals(me("role"))?me("id"):f.string("userId"));
            operation("exportExcel",obj("kind",f.string("kind"),"filters",filters),r->saveDocument("Bao-cao-"+today()+".xls","application/vnd.ms-excel",r.optString("document").getBytes(java.nio.charset.StandardCharsets.UTF_8)),true);
        });button(body,"Hủy",this::render);
    }
    private void exportCsv(){
        StringBuilder csv=new StringBuilder("\uFEFFNgày,Biển số,Loại chi phí,Nội dung,Số tiền,ODO,Người nhập,Nhập hộ\r\n");
        for(JSONObject t:sortedTransactions()){
            String[] cols={date(t.optString("date")),car(t.optString("carId")),category(t.optString("category")),t.optString("description"),String.valueOf(t.optDouble("amount")),String.valueOf(t.optDouble("odo")),person(t.optString("enteredBy")),t.optBoolean("onBehalf")?person(t.optString("enteredFor")):""};
            for(int i=0;i<cols.length;i++){if(i>0)csv.append(',');String value=cols[i];if(value.matches("^[=+@-].*"))value="'"+value;csv.append('"').append(value.replace("\"","\"\"")).append('"');}csv.append("\r\n");
        }
        saveDocument("Chi-phi-"+today()+".csv","text/csv",csv.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
    private void saveDocument(String name,String type,byte[] bytes){exportBytes=bytes;startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType(type).addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,name),SAVE_FILE);}
    private static byte[] read(InputStream stream,int limit)throws IOException{
        ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] block=new byte[8192];int n;
        while((n=stream.read(block))!=-1){if(out.size()+n>limit)throw new IOException("Tệp vượt giới hạn cho phép.");out.write(block,0,n);}return out.toByteArray();
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(result!=RESULT_OK||data==null){progress(false);attachmentPicked=null;backupPicked=null;return;}
        if(request==SAVE_FILE&&data.getData()!=null){
            Uri uri=data.getData();byte[] bytes=exportBytes;exportBytes=null;
            io.execute(()->{try(OutputStream out=getContentResolver().openOutputStream(uri)){if(out==null||bytes==null)throw new IOException();out.write(bytes);handler.post(()->message("Đã lưu tệp."));}catch(Exception e){handler.post(()->message("Không ghi được tệp."));}});
        }else if(request==PICK_FILE&&data.getData()!=null){
            Uri uri=data.getData();Consumer<JSONObject> attach=attachmentPicked;Consumer<String> restore=backupPicked;attachmentPicked=null;backupPicked=null;
            io.execute(()->{try(InputStream in=getContentResolver().openInputStream(uri)){
                if(in==null)throw new IOException();byte[] bytes=read(in,attach==null?200*1024*1024:2*1024*1024);
                if(restore!=null){byte[] payload=bytes;if(bytes.length>3&&bytes[0]==80&&bytes[1]==75){try(java.util.zip.ZipInputStream zip=new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(bytes))){java.util.zip.ZipEntry entry;payload=null;while((entry=zip.getNextEntry())!=null){if(entry.getName().equals("so-xe-to-chuc.enc.json")){payload=read(zip,200*1024*1024);break;}}if(payload==null)throw new java.io.IOException("ZIP không có bản sao lưu Sổ Xe Tổ Chức.");}}String content=new String(payload,java.nio.charset.StandardCharsets.UTF_8);handler.post(()->restore.accept(content));}
                else if(attach!=null){
                    String name="tep";try(android.database.Cursor cursor=getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(cursor!=null&&cursor.moveToFirst())name=cursor.getString(0);}
                    JSONObject file=obj("name",name,"type",getContentResolver().getType(uri)==null?"application/octet-stream":getContentResolver().getType(uri),"base64",android.util.Base64.encodeToString(bytes,android.util.Base64.NO_WRAP));handler.post(()->attach.accept(file));
                }
            }catch(Exception e){handler.post(()->message("Không đọc được tệp. Tệp đính kèm tối đa 2 MB; bản sao lưu tối đa 200 MB."));}});
        }
    }
    private final class Form{
        final String operationId=UUID.randomUUID().toString();
        final Map<String,View> views=new LinkedHashMap<>();
        final Map<String,String[]> options=new HashMap<>();
        final Map<String,String> dates=new HashMap<>();
        final Map<String,CheckBox> checks=new HashMap<>();
        final Map<String,LinearLayout> groups=new HashMap<>();
        final Set<String> secrets=new HashSet<>();
        final Set<String> groupedNumbers=new HashSet<>();
        JSONArray files;
        boolean calculating;
        EditText input(String key,String label,String initial,boolean numeric){
            LinearLayout group=column(body);groups.put(key,group);TextView fieldLabel=text(group,label,14,true);fieldLabel.setTextSize(14);fieldLabel.setTextColor(Color.rgb(59,81,102));fieldLabel.setPadding(dp(2),dp(12),dp(2),dp(5));EditText edit=new EditText(MainActivity.this);edit.setTextSize(17);edit.setSingleLine(!key.equals("note")&&!key.equals("description"));
            edit.setInputType(numeric?InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL:InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            if(key.equals("username"))edit.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            edit.setText(initial);edit.setMinHeight(dp(50));edit.setTypeface(fontRegular);edit.setTextColor(INK);edit.setBackground(shape(Color.WHITE,Color.rgb(207,217,225),10));edit.setPadding(dp(14),dp(10),dp(14),dp(10));group.addView(edit);views.put(key,edit);return edit;
        }
        void number(String key,String label,double value){if(!Double.isFinite(value))value=0;input(key,label,value==0?"":String.valueOf(value).replaceAll("\\.0$",""),true);}
        void password(String key,String label,String initial){
            secrets.add(key);EditText e=input(key,label,initial,false);e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
            CheckBox show=new CheckBox(MainActivity.this);show.setText("Hiện mật khẩu");body.addView(show);
            show.setOnCheckedChangeListener((v,shown)->{int pos=e.getSelectionStart();e.setInputType(InputType.TYPE_CLASS_TEXT|(shown?InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD:InputType.TYPE_TEXT_VARIATION_PASSWORD));e.setSelection(Math.max(0,pos));});
        }
        void options(String key,String label,String[] keys,String[] labels,String initial){
            LinearLayout group=column(body);groups.put(key,group);TextView fieldLabel=text(group,label,14,true);fieldLabel.setTextSize(14);fieldLabel.setTextColor(Color.rgb(59,81,102));fieldLabel.setPadding(dp(2),dp(12),dp(2),dp(5));Spinner spinner=new Spinner(MainActivity.this);ArrayAdapter<String> adapter=new ArrayAdapter<>(MainActivity.this,android.R.layout.simple_spinner_item,labels);adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            spinner.setAdapter(adapter);spinner.setMinimumHeight(dp(50));spinner.setBackground(shape(Color.WHITE,Color.rgb(207,217,225),10));spinner.setPadding(dp(6),dp(4),dp(6),dp(4));group.addView(spinner);views.put(key,spinner);options.put(key,keys);setChoice(key,initial);
        }
        void setChoice(String key,String value){String[] keys=options.get(key);for(int i=0;i<keys.length;i++)if(keys[i].equals(value)){((Spinner)views.get(key)).setSelection(i);return;}}
        void select(String key,String label,JSONArray rows,String display,String initial,boolean empty){
            int offset=empty?1:0;String[] keys=new String[rows.length()+offset],labels=new String[keys.length];if(empty){keys[0]="";labels[0]="—";}
            for(int i=0;i<rows.length();i++){JSONObject r=rows.optJSONObject(i);keys[i+offset]=r.optString("id");labels[i+offset]=r.optString(display);}options(key,label,keys,labels,initial);
        }
        void date(String key,String label,String initial,boolean optional){
            LinearLayout group=column(body);groups.put(key,group);TextView fieldLabel=text(group,label,14,true);fieldLabel.setTextSize(14);fieldLabel.setTextColor(Color.rgb(59,81,102));fieldLabel.setPadding(dp(2),dp(12),dp(2),dp(5));dates.put(key,initial);
            Button b=button(group,initial.isEmpty()?"Chọn ngày":MainActivity.date(initial),()->{
                Calendar c=Calendar.getInstance();String prior=dates.get(key);if(!prior.isEmpty()){String[] parts=prior.split("-");c.set(Integer.parseInt(parts[0]),Integer.parseInt(parts[1])-1,Integer.parseInt(parts[2]));}
                new DatePickerDialog(MainActivity.this,(v,y,m,d)->{String value=String.format(Locale.ROOT,"%04d-%02d-%02d",y,m+1,d);dates.put(key,value);((Button)views.get(key)).setText(MainActivity.date(value));},c.get(Calendar.YEAR),c.get(Calendar.MONTH),c.get(Calendar.DAY_OF_MONTH)).show();
            });views.put(key,b);if(optional)button(group,"Xóa ngày "+label.toLowerCase(Locale.ROOT),()->{dates.put(key,"");b.setText("Chọn ngày");});
        }
        void time(String key,String label,int hour,int minute){
            dates.put(key,String.format(Locale.ROOT,"%02d:%02d",hour,minute));text(body,label,14,true);
            Button b=button(body,dates.get(key),()->{String[] t=dates.get(key).split(":");new TimePickerDialog(MainActivity.this,(v,h,m)->{dates.put(key,String.format(Locale.ROOT,"%02d:%02d",h,m));((Button)views.get(key)).setText(dates.get(key));},Integer.parseInt(t[0]),Integer.parseInt(t[1]),true).show();});views.put(key,b);
        }
        String string(String key){
            if(dates.containsKey(key))return dates.get(key);
            if(options.containsKey(key)){int i=((Spinner)views.get(key)).getSelectedItemPosition();return i>=0?options.get(key)[i]:"";}
            View v=views.get(key);if(!(v instanceof EditText))return "";String value=((EditText)v).getText().toString();return secrets.contains(key)?value:value.trim();
        }
        double numeric(String key){
            String s=string(key);if(groupedNumbers.contains(key))s=s.replace(".","").replace(",",".");else s=s.replace(",",".");
            try{return s.isEmpty()?0:Double.parseDouble(s);}catch(Exception e){return Double.NaN;}
        }
        JSONObject values(JSONObject old,String...numericKeys){
            JSONObject o=obj("operationId",operationId);Set<String> nums=new HashSet<>(Arrays.asList(numericKeys));
            for(String k:views.keySet()){if(nums.contains(k)){double value=numeric(k);if(!Double.isFinite(value)){message("Giá trị số chưa đúng: "+k);return obj();}put(o,k,value);}else put(o,k,string(k));}
            for(String k:checks.keySet())put(o,k,checks.get(k).isChecked());if(old.has("id")){put(o,"id",old.optString("id"));put(o,"version",old.optInt("version"));}
            if(files!=null)put(o,"attachments",files);return o;
        }
        void moneyFormatting(String key){
            groupedNumbers.add(key);EditText e=(EditText)views.get(key);String original=e.getText().toString();e.setInputType(InputType.TYPE_CLASS_NUMBER);if(!original.isEmpty())e.setText(money(Double.parseDouble(original)));
            e.addTextChangedListener(new TextWatcher(){boolean changing;public void beforeTextChanged(CharSequence s,int st,int count,int after){}public void onTextChanged(CharSequence s,int st,int before,int count){}
                public void afterTextChanged(Editable s){if(changing)return;String digits=s.toString().replaceAll("[^0-9]","");if(digits.length()>13)digits=digits.substring(0,13);changing=true;String formatted=digits.isEmpty()?"":money(Double.parseDouble(digits));if(!s.toString().equals(formatted)){e.setText(formatted);e.setSelection(formatted.length());}changing=false;}
            });
        }
        void categoryVisibility(){
            Runnable update=()->{String c=string("category");for(String k:new String[]{"fuelPrice","liters","batteryFrom","batteryTo","repeatKm","repeatMonths","insuranceProvider","insurancePolicy","insuranceStart","insuranceExpiry"}){
                boolean show=k.equals("fuelPrice")||k.equals("liters")?c.equals("fuel"):k.equals("batteryFrom")||k.equals("batteryTo")?c.equals("charge"):k.startsWith("repeat")?c.equals("maintenance")||c.equals("major_maintenance")||c.equals("parts"):k.equals("insuranceProvider")||k.equals("insurancePolicy")?c.equals("insurance"):c.equals("insurance")||c.equals("inspection")||c.equals("road_fee");
                groups.get(k).setVisibility(show?View.VISIBLE:View.GONE);
            }if(c.equals("major_maintenance")&&numeric("repeatKm")==0)((EditText)views.get("repeatKm")).setText(money(20000));};
            ((Spinner)views.get("category")).setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> p,View v,int pos,long id){update.run();}public void onNothingSelected(AdapterView<?> p){}});update.run();
        }
        void fuelCalculation(){
            for(String key:new String[]{"amount","fuelPrice","liters"})((EditText)views.get(key)).addTextChangedListener(new TextWatcher(){
                public void beforeTextChanged(CharSequence s,int st,int count,int after){}public void onTextChanged(CharSequence s,int st,int before,int count){}
                public void afterTextChanged(Editable s){
                    if(calculating||!"fuel".equals(string("category")))return;double amount=numeric("amount"),price=numeric("fuelPrice"),liters=numeric("liters");calculating=true;
                    if(key.equals("liters")&&liters>0&&amount>0)((EditText)views.get("fuelPrice")).setText(String.format(Locale.ROOT,"%.2f",amount/liters));
                    else if(price>0&&amount>0)((EditText)views.get("liters")).setText(String.format(Locale.ROOT,"%.3f",amount/price));calculating=false;
                }
            });
        }
        void attachments(JSONObject old){
            try{files=old.optJSONArray("attachments")==null?new JSONArray():new JSONArray(old.optJSONArray("attachments").toString());}catch(Exception e){files=new JSONArray();}
            text(body,"Tệp đính kèm (tối đa 5 tệp, 2 MB/tệp)",15,true);LinearLayout container=column(body);renderFiles(container);
            button(body,"Thêm tệp",()->{if(files.length()>=5){message("Tối đa 5 tệp.");return;}attachmentPicked=file->{files.put(file);renderFiles(container);};backupPicked=null;startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),PICK_FILE);});
        }
        void renderFiles(LinearLayout container){
            container.removeAllViews();for(int i=0;i<files.length();i++){int index=i;JSONObject f=files.optJSONObject(i);button(container,"Bỏ: "+f.optString("name"),()->{files.remove(index);renderFiles(container);});}
        }
    }
}
