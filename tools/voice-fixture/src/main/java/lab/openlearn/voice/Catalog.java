package lab.openlearn.voice;

import android.media.AudioFormat;
import android.os.Build;
import android.speech.tts.*;
import android.util.Log;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.*;

/** Framework-bound, offline lab engine. Emits silence as an acknowledgement, not speech. */
public final class Catalog extends TextToSpeechService {
    private String announced="";
    private String mode(){
        if (!"ranchu".equals(Build.HARDWARE) && !"goldfish".equals(Build.HARDWARE)) return "inactive";
        try {
            String m=Files.readAllLines(new File(getFilesDir(),"mode").toPath()).get(0);
            if(Arrays.asList("none","network","local").contains(m))return m;
        } catch(IOException|IndexOutOfBoundsException ignored) { }
        return "inactive";
    }
    private static Voice voice(String name,Locale language,boolean network,Set<String> features){
        return new Voice(name,language,Voice.QUALITY_NORMAL,Voice.LATENCY_NORMAL,network,features);
    }
    private List<Voice> voices(String m){
        List<Voice> list=new ArrayList<>();
        if("inactive".equals(m))return list;
        list.add(voice("fr-local",Locale.FRANCE,false,Collections.emptySet()));
        if(!"none".equals(m)){
            list.add(voice("en-network",Locale.US,true,Collections.emptySet()));
            list.add(voice("en-missing",Locale.UK,false,Collections.singleton(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)));
        }
        if("local".equals(m))list.add(voice("en-local",Locale.US,false,Collections.emptySet()));
        return list;
    }
    @Override public synchronized List<Voice> onGetVoices(){
        String m=mode();
        if(!m.equals(announced))Log.i("OLT-F3-Voice","catalogRequested="+m);
        // Hold catalog enumeration, not Android's initialization task or the UI thread.
        if("local".equals(m)){
            File gate=new File(getFilesDir(),"initializing");
            long deadline=android.os.SystemClock.elapsedRealtime()+7000;
            File active=new File(getFilesDir(),"catalog-active");
            if(gate.exists())try{
                active.createNewFile();
                while(gate.exists() && android.os.SystemClock.elapsedRealtime()<deadline)
                    android.os.SystemClock.sleep(20);
            } catch(IOException e){throw new IllegalStateException(e);}
            finally{active.delete();}
        }
        List<Voice> result=voices(m);
        if(!m.equals(announced)){
            int localEnglish=0;
            for(Voice v: result) if("en".equals(v.getLocale().getLanguage()) &&
                !v.isNetworkConnectionRequired() &&
                !v.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)) localEnglish++;
            Log.i("OLT-F3-Voice","catalog="+m+" localEnglish="+localEnglish);
            announced=m;
        }
        return result;
    }
    @Override protected String[] onGetLanguage(){return new String[]{"fra","FRA",""};}
    @Override protected int onIsLanguageAvailable(String l,String c,String v){
        return onGetDefaultVoiceNameFor(l,c,v)==null?TextToSpeech.LANG_NOT_SUPPORTED:TextToSpeech.LANG_AVAILABLE;
    }
    @Override protected int onLoadLanguage(String l,String c,String v){return onIsLanguageAvailable(l,c,v);}
    @Override public String onGetDefaultVoiceNameFor(String l,String c,String v){
        for(Voice voice:voices(mode()))if(voice.getLocale().getISO3Language().equals(l))return voice.getName();
        return null;
    }
    @Override public int onIsValidVoiceName(String name){
        for(Voice v:voices(mode()))if(v.getName().equals(name))return TextToSpeech.SUCCESS;
        return TextToSpeech.ERROR;
    }
    @Override public int onLoadVoice(String n){return onIsValidVoiceName(n);}
    @Override protected void onStop(){}
    @Override protected void onSynthesizeText(SynthesisRequest r,SynthesisCallback cb){
        String m=mode();
        String[] pkgs=getPackageManager().getPackagesForUid(r.getCallerUid());
        if(pkgs==null || !Arrays.asList(pkgs).contains("org.openlearntube.android") || "inactive".equals(m)){cb.error();return;}
        boolean local="en-local".equals(r.getVoiceName());
        // Never log or retain an utterance, only compare the public fixture token.
        Log.i("OLT-F3-Voice","synthesis="+m+" local="+local+" fixtureMatch="+"ticket".contentEquals(r.getCharSequenceText()));
        if(!local){cb.error();return;}
        if(cb.start(16000,AudioFormat.ENCODING_PCM_16BIT,1)==TextToSpeech.SUCCESS){
            cb.audioAvailable(new byte[320],0,320);cb.done();
        }
    }
}
