package com.foldatlas.game

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.media.MediaPlayer
import android.media.SoundPool
import android.media.AudioAttributes
import org.json.JSONObject
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey

private fun sha(data:ByteArray)=MessageDigest.getInstance("SHA-256").digest(data).joinToString(""){"%02x".format(it.toInt() and 255)}
class WorldArt(val context:Context){
    lateinit var worlds:JSONObject
    val sprites=mutableMapOf<String,Bitmap>()
    private val hallCache=object:android.util.LruCache<Int,Bitmap>(2){}
    fun hall(ch:Int):Bitmap {hallCache.get(ch)?.let{return it};val b=context.assets.open("hall"+ch+".jpg").use{BitmapFactory.decodeStream(it)}?:error("Missing hall");hallCache.put(ch,b);return b}
    lateinit var reference:JSONObject
    lateinit var layouts:JSONObject
    lateinit var levelInfo:JSONObject
    lateinit var boardInfo:JSONObject
    fun campaign(progress:(Int)->Unit):List<Level> = context.assets.open("reference-campaign.tsv").bufferedReader().use{ReferenceCampaign.read(it.readText(),progress)}
    private val atlasCache=object:android.util.LruCache<String,Bitmap>(10){}
    fun atlas(name:String):Bitmap {atlasCache.get(name)?.let{return it};val b=context.assets.open(name+".webp").use{BitmapFactory.decodeStream(it)}?:error("Missing skin "+name);atlasCache.put(name,b);return b}
    fun label(key:String,lang:Int):String=reference.getJSONObject("dict").optJSONArray(key)?.optString(lang,key)?:key
    fun mechanics():List<String> = reference.getJSONArray("mechanics").let{a->List(a.length()){a.getString(it)}}
    fun levelMechanics(d:Level):List<String> = buildList{
        for((chars,name) in listOf("*" to "star","o" to "prism","/\\-|" to "mirror","123456" to "portal","4" to "portalCharge","5" to "portalBrake","6" to "portalTurn","K" to "key","D" to "door","Ll" to "laser","X" to "trap","C" to "charge","P" to "pulse","F" to "frost","V" to "drain","A" to "checkpoint","G" to "gravity","B" to "fragile","+" to "bonus"))if(d.cells(chars).isNotEmpty()&&name in mechanics())add(name)
        if(d.guards.isNotEmpty())add("sentinel")
    }.distinct().take(5)
    fun levelLabel(d:Level,lang:Int):String=levelInfo.getJSONArray("names").getJSONArray(d.number-1).getString(lang)
    fun levelTip(d:Level,lang:Int):String=if(d.number<=9)reference.getJSONArray("tips").getJSONArray(d.number-1).getString(lang)else reference.getJSONObject("familyTips").getJSONArray(d.family).getString(lang)
    fun load(progress:(Int)->Unit,loadingArt:(Bitmap,Bitmap)->Unit){
        val raw=context.assets.open("integrity.json").use{it.readBytes()}
        check(sha(raw)==BuildConfig.ASSET_MANIFEST_SHA){"Invalid game assets"}
        val manifest=JSONObject(raw.toString(Charsets.UTF_8))
        // Verify the actual game sprite sheet and logo first, then publish them to the loading screen.
        fun verified(file:String):ByteArray {
            val data=context.assets.open(file).use{it.readBytes()}
            check(sha(data)==manifest.getString(file)){"Damaged asset: "+file}
            return data
        }
        fun bitmap(file:String):Bitmap {val data=verified(file);return BitmapFactory.decodeByteArray(data,0,data.size)?:error("Invalid loading artwork: "+file)}
        val logo=bitmap("logo.png")
        val objects=bitmap("ref-objects0.webp")
        sprites["logo"]=logo
        atlasCache.put("ref-objects0",objects)
        loadingArt(objects,logo)
        val files=manifest.keys().asSequence().toList();var n=0
        for(file in files){
            val data=context.assets.open(file).use{it.readBytes()}
            check(sha(data)==manifest.getString(file)){"Damaged asset: "+file}
            if(file=="worlds.json")worlds=JSONObject(data.toString(Charsets.UTF_8))
            if(file=="reference-text.json")reference=JSONObject(data.toString(Charsets.UTF_8))
            if(file=="reference-layouts.json")layouts=JSONObject(data.toString(Charsets.UTF_8))
            if(file=="reference-levels.json")levelInfo=JSONObject(data.toString(Charsets.UTF_8))
            if(file=="reference-boards.json")boardInfo=JSONObject(data.toString(Charsets.UTF_8))
            if(file.endsWith(".png")&&!file.startsWith("ref-"))sprites[file.removeSuffix(".png")]=BitmapFactory.decodeByteArray(data,0,data.size)?:error("Invalid sprite")
            progress(++n*95/files.size)
        }
        // Decode only the active hall at original resolution; avoid downsampling and retaining twenty bitmaps.
        hall(0);progress(100)
    }
    fun color(ch:Int,key:String)=Color.parseColor(worlds.getJSONArray("theme").getJSONObject(ch.coerceIn(0,19)).getString(key))
    fun realm(ch:Int,lang:Int)=worlds.getJSONArray("realms").getJSONArray(ch.coerceIn(0,19)).getString(lang)
}
class ProgressStore(context:Context){
    private val prefs=context.getSharedPreferences("atlas_native_secure_v15",Context.MODE_PRIVATE)
    var data=JSONObject();private set
    var integrityWarning=false;private set
    private fun secret():SecretKey{
        val alias="atlas_progress_v15"
        val store=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
        (store.getKey(alias,null) as? SecretKey)?.let{return it}
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256,"AndroidKeyStore").apply{
            init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY).setDigests(KeyProperties.DIGEST_SHA256).build())
        }.generateKey()
    }
    private fun mac(text:String)=Mac.getInstance("HmacSHA256").apply{init(secret())}.doFinal(text.toByteArray(Charsets.UTF_8))
    init {
        val raw=prefs.getString("state",null)
        val signature=prefs.getString("mac",null)
        if(raw!=null){try{
            val expected=android.util.Base64.decode(signature?:error("Missing MAC"),android.util.Base64.NO_WRAP)
            check(MessageDigest.isEqual(expected,mac(raw)))
            data=JSONObject(raw)
        }catch(e:Exception){integrityWarning=true}}
    }
    var lang:Int
        get()=data.optInt("lang",0).coerceIn(0,3)
        set(v){data.put("lang",v);persist()}
    var mode:GameMode
        get()=GameMode.entries.getOrElse(data.optInt("mode",0)){GameMode.CAMPAIGN}
        set(v){data.put("mode",v.ordinal);persist()}
    var sound:Boolean
        get()=data.optBoolean("sound",true)
        set(v){data.put("sound",v);persist()}
    var music:Boolean
        get()=data.optBoolean("music",true)
        set(v){data.put("music",v);persist()}
    var practice:Boolean
        get()=data.optBoolean("practice",false)
        set(v){data.put("practice",v);persist()}
    val unlocked get()=data.optInt("unlocked",0).coerceIn(0,999)
    var last:Int
        get()=data.optInt("last",0).coerceIn(0,999)
        set(v){data.put("last",v);persist()}
    private fun records(m:GameMode):JSONObject{val key="records_"+m.name;return data.optJSONObject(key)?:JSONObject().also{data.put(key,it)}}
    fun stars(index:Int,m:GameMode=mode)=records(m).optJSONObject(index.toString())?.optInt("stars")?:0
    fun best(index:Int,m:GameMode=mode)=records(m).optJSONObject(index.toString())?.optInt("score")?:0
    fun totalStars():Int=(0..999).sumOf{stars(it)}
    fun win(e:Engine){
        if(practice)return
        val i=e.level.number-1;val r=records(e.mode)
        r.put(i.toString(),JSONObject().put("stars",maxOf(e.stars(),stars(i,e.mode))).put("score",maxOf(e.score,best(i,e.mode))))
        if(e.mode==GameMode.CAMPAIGN)data.put("unlocked",maxOf(unlocked,(i+1).coerceAtMost(999)))
        persist()
    }
    fun persist(){try{val raw=data.toString();val sig=android.util.Base64.encodeToString(mac(raw),android.util.Base64.NO_WRAP);prefs.edit().putString("state",raw).putString("mac",sig).apply()}catch(e:Exception){integrityWarning=true}}
}
class AtlasAudio(private val context:Context,private val store:ProgressStore){
    private val pool=SoundPool.Builder().setMaxStreams(5).setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build()
    private val ids=mutableMapOf<String,Int>();private var player:MediaPlayer?=null
    fun load(){
        for(k in listOf("aim","wall","mirror","star","portal","key","hurt","win","lose"))try{context.assets.openFd(k+".wav").use{ids[k]=pool.load(it,1)}}catch(_:Exception){}
        try{context.assets.openFd("ambient.mp3").use{a->player=MediaPlayer().apply{setDataSource(a.fileDescriptor,a.startOffset,a.length);isLooping=true;setVolume(.22f,.22f);prepare()}}}catch(_:Exception){}
    }
    fun play(k:String){if(store.sound)ids[k]?.let{pool.play(it,.65f,.65f,1,0,1f)}}
    fun resume(){if(store.music)runCatching{player?.start()}}
    fun pause(){runCatching{player?.pause()}}
    fun destroy(){pause();player?.release();pool.release()}
}
