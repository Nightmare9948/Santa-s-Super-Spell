package com.christmasraid.client;

import com.christmasraid.Raid;
import com.christmasraid.config.RaidConfig;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.*;
import net.minecraft.text.Text;
import java.lang.reflect.Field;
import java.util.*;

final class RaidSettings extends Screen {
    private final Screen parent;
    private final RaidConfig.Client draft;
    private final RaidConfig.Server rules;
    private final List<ClickableWidget> editors=new ArrayList<>();
    private final List<Label> labels=new ArrayList<>();
    private final Map<String,String> invalid=new HashMap<>();
    private boolean serverTab, local;
    private int offset,total,visible,left,right;
    private String query="";
    private Text status=Text.empty();
    private record Label(Text text,int y,Tooltip tooltip,boolean group){}
    RaidSettings(Screen parent){
        super(t("title"));this.parent=parent;
        draft=RaidConfig.decode(RaidConfig.encode(RaidConfig.client),new RaidConfig.Client());
        local=net.minecraft.client.MinecraftClient.getInstance().getServer()!=null && !net.minecraft.client.MinecraftClient.getInstance().getServer().isRemote();
        rules=RaidConfig.decode(RaidConfig.encode(local?RaidConfig.server:RaidClient.synced),new RaidConfig.Server());
    }
    private static Text t(String key,Object... args){return Text.translatable("christmas_raid.settings."+key,args);}
    private void button(String name,int x,int y,int w,Runnable job){addDrawableChild(ButtonWidget.builder(t(name),b->job.run()).dimensions(x,y,w,20).build());}
    @Override protected void init(){
        int span=Math.min(480,width-18);left=(width-span)/2;right=left+span;visible=Math.max(1,(height-116)/24);
        button("client",left,27,span/2-2,()->switchTab(false));button("server",left+span/2,27,span/2,()->switchTab(true));
        TextFieldWidget search=new TextFieldWidget(textRenderer,left,52,span,19,t("search"));
        search.setPlaceholder(t("search"));search.setText(query);search.setChangedListener(v->{query=v;offset=0;rows();});addDrawableChild(search);
        int w=span/3;button("reset_page",left,height-25,w-2,this::resetPage);button("cancel",left+w,height-25,w-2,this::close);button("save",left+2*w,height-25,span-2*w,this::save);
        rows();
    }
    private void switchTab(boolean server){serverTab=server;offset=0;status=Text.empty();rows();}
    private Object target(){return serverTab?rules:draft;}
    private Object defaults(){return serverTab?new RaidConfig.Server():new RaidConfig.Client();}
    private boolean editable(){return !serverTab||local;}
    private static Object get(Field f,Object o){try{return f.get(o);}catch(IllegalAccessException e){throw new IllegalStateException(e);}}
    private static void set(Field f,Object o,Object v){try{f.set(o,v);}catch(IllegalAccessException e){throw new IllegalStateException(e);}}
    private String group(String key){
        if(!serverTab)return key.startsWith("sound")?"audio":(key.startsWith("map")||key.equals("void_map_board"))?"map":"visuals";
        if(key.startsWith("cooldown")||key.startsWith("map")||key.startsWith("max_marks"))return "marking";
        if(key.startsWith("flight")||key.startsWith("max_show")||key.startsWith("speed")||key.startsWith("cutscene"))return "route";
        if(key.startsWith("gifts")||key.startsWith("gift_spawn")||key.startsWith("gift_fuse"))return "drop";
        if(key.startsWith("gift_block")||key.startsWith("cast_block"))return "blocks";
        if(key.startsWith("creative")||key.startsWith("drop_items")||key.startsWith("fire")||key.startsWith("self_"))return "rules";
        return "damage";
    }
    private record Row(String group,Field field){}
    private void rows(){
        for(var w:editors){if(getFocused()==w)setFocused(null);remove(w);}editors.clear();labels.clear();
        Map<String,List<Field>> byGroup=new LinkedHashMap<>();String q=query.toLowerCase(Locale.ROOT).trim();
        for(Field f:target().getClass().getFields()){
            String key=f.getName();if(!key.contains(q)&&!t("field."+key).getString().toLowerCase(Locale.ROOT).contains(q)&&!t("group."+group(key)).getString().toLowerCase(Locale.ROOT).contains(q))continue;
            byGroup.computeIfAbsent(group(key),g->new ArrayList<>()).add(f);
        }
        List<Row> list=new ArrayList<>();byGroup.forEach((g,fs)->{list.add(new Row(g,null));for(Field f:fs)list.add(new Row(g,f));});total=list.size();offset=Math.clamp(offset,0,Math.max(0,total-visible));
        for(int i=offset;i<Math.min(total,offset+visible);i++){
            Row r=list.get(i);int y=84+(i-offset)*24;
            if(r.field==null) labels.add(new Label(t("group."+r.group),y,null,true));else field(r.field,y);
        }
    }
    private <T extends ClickableWidget> T editor(T w){w.active=editable();editors.add(w);return addDrawableChild(w);}
    private static Text value(Object v){return v instanceof Boolean b?t(b?"on":"off"):v instanceof Enum<?> e?t("enum."+e.name()):Text.literal(v.toString());}
    private void field(Field f,int y){
        String key=f.getName();Object target=target(),def=get(f,defaults()),v=get(f,target);int start=left+(right-left)/2,resetX=right-24;
        var range=RaidConfig.NUMBERS.get(key);
        Text description=t("field."+key).copy().append("\n").append(t("default_value",value(def)));
        if(range!=null)description=description.copy().append("\n").append(t("range",range.min(),range.max(),t("unit."+range.unit())));
        Tooltip tip=Tooltip.of(description);labels.add(new Label(t("field."+key),y,tip,false));
        if(range!=null){
            int inputW=Math.max(42,(right-left)/7),sliderW=Math.max(22,resetX-start-inputW-6);
            TextFieldWidget input=editor(new TextFieldWidget(textRenderer,start+sliderW+3,y,inputW,20,t("field."+key)));
            input.setMaxLength(10);input.setText(invalid.getOrDefault(key,v.toString()));input.setTooltip(tip);
            if(invalid.containsKey(key))input.setEditableColor(0xff7777);
            Numeric slider=editor(new Numeric(f,target,range,start,y,sliderW,input));slider.setTooltip(tip);
            input.setChangedListener(s->{
                if(slider.updating)return;
                try{double d=Double.parseDouble(s);RaidConfig.setNumber(f,target,d);invalid.remove(key);input.setEditableColor(0xe0e0e0);slider.fromValue(d);}
                catch(IllegalArgumentException|IllegalAccessException e){invalid.put(key,s);input.setEditableColor(0xff7777);}
            });
        }else{
            List<Object> values=v instanceof Boolean?List.of(false,true):Arrays.asList(f.getType().getEnumConstants());
            var widget=CyclingButtonWidget.builder(RaidSettings::value).values(values).initially(v).omitKeyText().build(start,y,resetX-start-4,20,t("field."+key),(b,next)->set(f,target,next));
            editor(widget).setTooltip(tip);
        }
        editor(ButtonWidget.builder(t("reset_symbol"),b->{set(f,target,def);invalid.remove(key);rows();}).dimensions(resetX,y,22,20).tooltip(Tooltip.of(t("reset_one"))).build());
    }
    private final class Numeric extends SliderWidget {
        final Field field;final Object target;final RaidConfig.Range range;final TextFieldWidget input;boolean updating;
        Numeric(Field f,Object target,RaidConfig.Range r,int x,int y,int w,TextFieldWidget input){super(x,y,w,20,Text.empty(),0);this.field=f;this.target=target;range=r;this.input=input;fromValue(((Number)get(f,target)).doubleValue());}
        void fromValue(double n){value=(n-range.min())/(range.max()-range.min());updateMessage();}
        @Override protected void updateMessage(){if(field!=null)setMessage(RaidSettings.value(get(field,target)));}
        @Override protected void applyValue(){
            double v=range.min()+(range.max()-range.min())*value;v=field.getType()==int.class?Math.rint(v):Math.round(v*100d)/100d;
            try{RaidConfig.setNumber(field,target,v);invalid.remove(field.getName());updating=true;input.setText(get(field,target).toString());input.setEditableColor(0xe0e0e0);}
            catch(IllegalAccessException|IllegalArgumentException ignored){}finally{updating=false;}
        }
    }
    private void resetPage(){if(!editable())return;Object def=defaults(),t=target();for(Field f:t.getClass().getFields()){set(f,t,get(f,def));invalid.remove(f.getName());} rows();}
    private void save(){
        if(!invalid.isEmpty()){status=t("invalid");return;}
        try{
            RaidConfig.save("client",draft);RaidConfig.client=draft;
            if(local&&client.getServer()!=null){RaidConfig.save("server",rules);var server=client.getServer();server.execute(()->Raid.reload(server));}
            close();
        }catch(java.io.IOException e){status=t("save_failed");}
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
        if(y>=80&&y<height-30){int n=Math.clamp(offset-(int)Math.signum(dy)*2,0,Math.max(0,total-visible));if(offset!=n){offset=n;rows();}return true;}
        return super.mouseScrolled(x,y,dx,dy);
    }
    @Override public void renderBackground(DrawContext ctx,int x,int y,float delta){
        // Screen.render calls this before drawing widgets. Keep all text above the background.
        ctx.fill(0,0,width,height,0xff202a36);
    }
    @Override public void render(DrawContext ctx,int x,int y,float delta){
        super.render(ctx,x,y,delta);
        ctx.drawCenteredTextWithShadow(textRenderer,title,width/2,8,0xffe2f6df);
        Text sub=status.getString().isEmpty()?t(serverTab?(local?"local":"readonly"):"client_hint"):status;
        ctx.drawCenteredTextWithShadow(textRenderer,sub,width/2,73,0xffb7cbd5);
        for(Label l:labels){
            if(l.group)ctx.fill(left,l.y,right,l.y+18,0x80536a69);
            var text=textRenderer.trimToWidth(l.text.getString(),(right-left)/2-7);ctx.drawTextWithShadow(textRenderer,text,left+3,l.y+6,l.group?0xffe5ebae:0xffdbe5e6);
            if(l.tooltip!=null&&x>=left&&x<left+(right-left)/2&&y>=l.y&&y<l.y+20)ctx.drawOrderedTooltip(textRenderer,l.tooltip.getLines(client),x,y);
        }
    }
    @Override public void close(){client.setScreen(parent);}
}
