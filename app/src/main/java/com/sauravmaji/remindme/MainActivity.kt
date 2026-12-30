package com.sauravmaji.remindme
import android.app.*
import android.content.*
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import android.text.TextWatcher
import android.text.Editable
import org.json.JSONArray
import org.json.JSONObject
import java.text.DateFormat
import java.util.*

data class Reminder(val id:Long,val title:String,val note:String,val time:Long,val list:String,val priority:Int,val repeat:String,val done:Boolean)
object Store {
 private const val PREF="remindme"
 fun all(c:Context):MutableList<Reminder>{val a=JSONArray(c.getSharedPreferences(PREF,0).getString("items","[]"));return MutableList(a.length()){i->val o=a.getJSONObject(i);Reminder(o.getLong("id"),o.getString("title"),o.optString("note"),o.getLong("time"),o.optString("list","Personal"),o.optInt("priority",1),o.optString("repeat","Never"),o.optBoolean("done"))}}
 fun save(c:Context,x:List<Reminder>){val a=JSONArray();x.forEach{r->a.put(JSONObject().put("id",r.id).put("title",r.title).put("note",r.note).put("time",r.time).put("list",r.list).put("priority",r.priority).put("repeat",r.repeat).put("done",r.done))};c.getSharedPreferences(PREF,0).edit().putString("items",a.toString()).apply()}
}
class MainActivity:Activity(){
 private lateinit var root:LinearLayout;private lateinit var rows:LinearLayout;private lateinit var search:EditText
 private var filter="All";private var selected="All";private val ink=Color.rgb(35,42,59)
 override fun onCreate(b:Bundle?){super.onCreate(b);window.statusBarColor=Color.rgb(247,248,252);window.navigationBarColor=Color.WHITE;if(Build.VERSION.SDK_INT>=23)window.decorView.systemUiVisibility=View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
 if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0)requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"),8)
 val nm=getSystemService(NOTIFICATION_SERVICE) as NotificationManager;if(Build.VERSION.SDK_INT>=26)nm.createNotificationChannel(NotificationChannel("reminders","Reminders",NotificationManager.IMPORTANCE_HIGH))
 root=LinearLayout(this).apply{orientation=1;setPadding(20,18,20,12);setBackgroundColor(Color.rgb(247,248,252))};setContentView(root);render()}
 private fun txt(s:String,n:Float=15f,b:Boolean=false)=TextView(this).apply{text=s;textSize=n;setTextColor(ink);if(b)setTypeface(null,1)}
 private fun render(){root.removeAllViews();root.addView(txt("REMINDME",12f,true));root.addView(txt("Your day, in order.",27f,true).apply{setPadding(0,5,0,14)})
 search=EditText(this).apply{hint="Search reminders";isSingleLine=true;setPadding(15,5,15,5);setBackgroundColor(Color.WHITE);addTextChangedListener(object:TextWatcher{override fun beforeTextChanged(s:CharSequence?,a:Int,c:Int,f:Int){};override fun onTextChanged(s:CharSequence?,a:Int,b:Int,c:Int){renderRows()};override fun afterTextChanged(e:Editable?) {}})}
 root.addView(search,LinearLayout.LayoutParams(-1,52));val filters=LinearLayout(this)
 listOf("All","Today","Upcoming","Completed").forEach{f->filters.addView(Button(this).apply{text=f;isAllCaps=false;textSize=10f;setOnClickListener{filter=f;render()}})};root.addView(filters)
 root.addView(txt("MY LISTS",12f,true).apply{setPadding(0,10,0,2)});val ls=LinearLayout(this)
 (listOf("All","Personal","Work","Shopping")+Store.all(this).map{it.list}).distinct().forEach{l->ls.addView(Button(this).apply{text=l;isAllCaps=false;textSize=10f;setOnClickListener{selected=l;render()}})};root.addView(ls)
 val head=LinearLayout(this).apply{gravity=Gravity.CENTER_VERTICAL};head.addView(txt(if(filter=="Completed")"Completed" else "Reminders",20f,true),LinearLayout.LayoutParams(0,-2,1f));head.addView(Button(this).apply{text="+ New";isAllCaps=false;setOnClickListener{edit(null)}});root.addView(head)
 val sc=ScrollView(this);rows=LinearLayout(this).apply{orientation=1};sc.addView(rows);root.addView(sc,LinearLayout.LayoutParams(-1,0,1f));renderRows()}
 private fun renderRows(){if(!::rows.isInitialized)return;rows.removeAllViews();val q=search.text.toString().lowercase();val today=Calendar.getInstance();val now=System.currentTimeMillis()
 val items=Store.all(this).filter{r->(selected=="All"||r.list==selected)&&(r.title.lowercase().contains(q)||r.note.lowercase().contains(q))&&when(filter){"Completed"->r.done;"Today"->!r.done&&Calendar.getInstance().run{timeInMillis=r.time;get(Calendar.YEAR)==today.get(Calendar.YEAR)&&get(Calendar.DAY_OF_YEAR)==today.get(Calendar.DAY_OF_YEAR)};"Upcoming"->!r.done&&r.time>now;else->!r.done}}.sortedBy{it.time}
 if(items.isEmpty()){rows.addView(txt("Nothing here yet. Tap + New to add a reminder.").apply{setPadding(8,28,8,8)});return}
 items.forEach{r->val card=LinearLayout(this).apply{orientation=0;setPadding(8,10,4,10);setBackgroundColor(Color.WHITE)}
 val cb=CheckBox(this).apply{isChecked=r.done;setOnCheckedChangeListener{_,v->val a=Store.all(this@MainActivity);val ix=a.indexOfFirst{it.id==r.id};if(ix>=0){a[ix]=a[ix].copy(done=v);Store.save(this@MainActivity,a);if(v)Alarm.cancel(this@MainActivity,r.id)else Alarm.schedule(this@MainActivity,a[ix]);renderRows()}}};card.addView(cb)
 val info=LinearLayout(this).apply{orientation=1};info.addView(txt(r.title,16f,true));info.addView(txt(DateFormat.getDateTimeInstance(DateFormat.MEDIUM,DateFormat.SHORT).format(Date(r.time))+" · "+r.list+" · "+r.repeat,11f));if(r.note.isNotBlank())info.addView(txt(r.note,12f));card.addView(info,LinearLayout.LayoutParams(0,-2,1f))
 card.addView(Button(this).apply{text="⋮";setOnClickListener{PopupMenu(this@MainActivity,this).apply{menu.add("Edit").setOnMenuItemClickListener{edit(r);true};menu.add("Delete").setOnMenuItemClickListener{Alarm.cancel(this@MainActivity,r.id);val a=Store.all(this@MainActivity);a.removeAll{it.id==r.id};Store.save(this@MainActivity,a);renderRows();true}}.show()}})
 rows.addView(card);rows.addView(View(this).apply{setBackgroundColor(Color.LTGRAY)},LinearLayout.LayoutParams(-1,1))}}
 private fun edit(old:Reminder?){val box=LinearLayout(this).apply{orientation=1;setPadding(18,4,18,4)}
 val title=EditText(this).apply{hint="Reminder title";setText(old?.title?:"")};val note=EditText(this).apply{hint="Notes (optional)";setText(old?.note?:"")};val list=EditText(this).apply{hint="List";setText(old?.list?:"Personal")}
 val pri=Spinner(this).apply{adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,listOf("Low priority","Normal priority","High priority"));setSelection(old?.priority?:1)}
 val rep=Spinner(this).apply{adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,listOf("Never","Daily","Weekly","Monthly"));setSelection(listOf("Never","Daily","Weekly","Monthly").indexOf(old?.repeat?:"Never").coerceAtLeast(0))}
 var at=old?.time?:System.currentTimeMillis()+3600000;val date=Button(this).apply{text=DateFormat.getDateTimeInstance().format(Date(at));isAllCaps=false;setOnClickListener{val c=Calendar.getInstance().apply{timeInMillis=at};DatePickerDialog(this@MainActivity,{_,y,m,d->c.set(y,m,d);TimePickerDialog(this@MainActivity,{_,h,mi->c.set(Calendar.HOUR_OF_DAY,h);c.set(Calendar.MINUTE,mi);c.set(Calendar.SECOND,0);at=c.timeInMillis;this.text=DateFormat.getDateTimeInstance().format(Date(at))},c.get(Calendar.HOUR_OF_DAY),c.get(Calendar.MINUTE),false).show()},c.get(Calendar.YEAR),c.get(Calendar.MONTH),c.get(Calendar.DAY_OF_MONTH)).show()}}
 listOf(title,note,list,pri,rep,date).forEach{box.addView(it)}
 AlertDialog.Builder(this).setTitle(if(old==null)"New reminder" else "Edit reminder").setView(box).setNegativeButton("Cancel",null).setPositiveButton("Save"){_,_->val t=title.text.toString().trim();if(t.isEmpty())return@setPositiveButton;val a=Store.all(this);if(old!=null)a.removeAll{it.id==old.id};val r=Reminder(old?.id?:System.currentTimeMillis(),t,note.text.toString(),at,list.text.toString().ifBlank{"Personal"},pri.selectedItemPosition,rep.selectedItem.toString(),false);a.add(r);Store.save(this,a);Alarm.schedule(this,r);render()}.show()}
}
object Alarm{
 fun schedule(c:Context,r:Reminder){if(r.done)return;val i=Intent(c,ReminderReceiver::class.java).putExtra("id",r.id).putExtra("title",r.title).putExtra("note",r.note).putExtra("repeat",r.repeat);val p=PendingIntent.getBroadcast(c,r.id.toInt(),i,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE);val am=c.getSystemService(Context.ALARM_SERVICE) as AlarmManager;if(Build.VERSION.SDK_INT>=23){if(Build.VERSION.SDK_INT>=31&&!am.canScheduleExactAlarms())am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,r.time,p)else am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,r.time,p)}else am.setExact(AlarmManager.RTC_WAKEUP,r.time,p)}
 fun cancel(c:Context,id:Long){val p=PendingIntent.getBroadcast(c,id.toInt(),Intent(c,ReminderReceiver::class.java),PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE);if(p!=null)(c.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(p)}
}
class ReminderReceiver:BroadcastReceiver(){override fun onReceive(c:Context,i:Intent){val id=i.getLongExtra("id",0);val n=c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager;val b=if(Build.VERSION.SDK_INT>=26)Notification.Builder(c,"reminders")else Notification.Builder(c);n.notify(id.toInt(),b.setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(i.getStringExtra("title")?:"Reminder").setContentText(i.getStringExtra("note")?.ifBlank{"It's time"}?:"It's time").setAutoCancel(true).build())
 val a=Store.all(c);val r=a.firstOrNull{it.id==id}?:return;val cal=Calendar.getInstance().apply{timeInMillis=r.time;when(r.repeat){"Daily"->add(Calendar.DAY_OF_YEAR,1);"Weekly"->add(Calendar.WEEK_OF_YEAR,1);"Monthly"->add(Calendar.MONTH,1);else->return}};val ix=a.indexOfFirst{it.id==id};a[ix]=r.copy(time=cal.timeInMillis);Store.save(c,a);Alarm.schedule(c,a[ix])}}
class BootReceiver:BroadcastReceiver(){override fun onReceive(c:Context,i:Intent){Store.all(c).filter{!it.done}.forEach{Alarm.schedule(c,it)}}}
