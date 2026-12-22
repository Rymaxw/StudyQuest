package com.studyquest.ui.battle;

import java.util.Arrays;
import com.studyquest.ui.common.JournalArt;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import static java.lang.Math.*;

final class BattlePainter {
    private static final int W=384, H=96, INK=0x180f25, WHITE=0xfff6cc, GOLD=0xffc55e,
            RED=0xef433d, MINT=0x66ffdc, PURPLE=0xc692ff, SKIN=0xffcd87;
    private final WritableImage frame=new WritableImage(W,H);
    private final int[] pixels=new int[W*H];
    private int ox,oy;

    private static int q(double x){return (int)round(x);}
    private static double unit(double v){return max(0,min(1,v));}
    private static double ramp(double p,double from,double to){return unit((p-from)/(to-from));}
    private static double pulse(double p,double a,double b,double c){
        return min(ramp(p,a,b),ramp(p,c,b));
    }
    private void origin(int x,int y){ox=x;oy=y;}
    private void box(int x,int y,int w,int h,int color){
        int l=max(0,x+ox),r=min(W,x+ox+w);
        if(l>=r)return;
        for(int i=max(0,y+oy);i<min(H,y+oy+h);i++)
            Arrays.fill(pixels,i*W+l,i*W+r,color|0xff000000);
    }
    private void oval(int x,int y,int w,int h,int color){
        for(int i=-h;i<=h;i++){
            int u=q(w*sqrt(1-pow(i/(h+.2),2)));
            box(x-u,y+i,2*u+1,1,color);
        }
    }
    private void line(int x,int y,int u,int v,int size,int color){
        int n=max(1,max(abs(u-x),abs(v-y)));
        for(int i=0;i<=n;i++)
            box(x+q((u-x)*i/(double)n),y+q((v-y)*i/(double)n),size,size,color);
    }
    private void star(int x,int y,int r,int c){
        box(x-r,y,2*r+1,1,c);box(x,y-r,1,2*r+1,c);box(x,y,1,1,WHITE);
    }
    private void poly(int color,int... p){
        int top=H-oy,bottom=-oy;
        for(int i=1;i<p.length;i+=2){top=min(top,p[i]);bottom=max(bottom,p[i]);}
        int[] cuts=new int[p.length/2];
        for(int y=top;y<bottom;y++){
            int n=0;
            for(int i=0,j=p.length-2;i<p.length;j=i,i+=2){
                int a=p[i+1],b=p[j+1];
                if((a<=y)!=(b<=y))cuts[n++]=p[i]+q((p[j]-p[i])*(y-a)/(double)(b-a));
            }
            Arrays.sort(cuts,0,n);
            for(int i=0;i<n;i+=2)box(cuts[i],y,cuts[i+1]-cuts[i],1,color);
        }
    }
    private static int mix(int a,int b,double f){
        int c=0;
        for(int s=0;s<=16;s+=8)c|=q(((a>>s)&255)*(1-f)+((b>>s)&255)*f)<<s;
        return c;
    }

    private void sunset(double t){
        origin(0,0);
        int[] sky={0x211939,0x553057,0xa44464,0xeb6b59,0xffaa58,0xffdb83};
        for(int i=0;i<80;i++)box(0,i,W,1,mix(sky[i/16],sky[1+i/16],(i%16)/16.0));
        for(int i=1;i<51;i++)star(i*139%384,i*53%36,i%8==0?1:0,i%2==0?GOLD:WHITE);
        for(int i=0;i<3;i++)oval(192,50,32-i*5,32-i*5,new int[]{0xd96059,0xff9857,0xffe499}[i]);
        for(int i=0;i<27;i++){
            int x=(int)((i*83+t*2)%460)-70,y=17+i*17%43;
            box(x,y,14+i%6*7,1+i%2,mix(sky[y/16],0xffbc87,.43));
        }
        for(int k=0;k<3;k++)for(int x=0;x<W;x++){
            int y=q(43+k*14+8*sin(.055*x+k)+5*sin(.123*x)+2*sin(.244*x)+10*cos((x-190)/36));
            box(x,y,1,85-y,new int[]{0xa14057,0x662949,0x39203f}[k]);
        }
        for(int x:new int[]{-3,19,124,244,355,377}){
            int y=x>100&&x<300?57:20+abs(x)%19;
            box(x,y,12,84-y,0x341d3a);box(x+2,y+5,2,80-y,0x201531);
            box(x-2,y,16,4,0x211530);box(x+7,y+8,2,8,0xe46351);box(x+7,y+9,1,5,GOLD);
            for(int j=0;j<3;j++)box(x+j*5,y-3,3,4,0x211530);
            box(x<192?x+11:x,y+4,1,77-y,0x884058);
        }
        for(int j=0;j<42;j++)box((int)((j*71+t*6)%W),81-(int)((j*17+t*10)%53),1,1+j%2,j%3==0?RED:GOLD);
        box(0,82,W,14,INK);
        for(int i=0;i<17;i++){
            int x=i*25-4;
            box(x,82,24,8,0x743647);box(x,82,24,2,0xc66655);box(x+3,85,12,1,0x934653);
            box(x-11,91,24,5,0x412339);box(x+1,82,5+i%4,1,0xff985d);
        }
    }

    private static int tint(String id){
        return switch(id.split("_")[0]){
            case "WOOD","LEATHER" -> 0xd99756;
            case "IRON" -> 0xb5cee0;
            case "GOLD","SUN" -> GOLD;
            case "WATER" -> 0x42baff;
            case "FIRE","BLACK" -> RED;
            case "STAR" -> 0x97bdff;
            case "LIGHT" -> WHITE;
            case "DIAMOND" -> 0x86ffff;
            case "OBSIDIAN","MAGE" -> PURPLE;
            case "COSMIC" -> 0xff79ec;
            default -> SKIN;
        };
    }
    private void gear(Image image,int x,int y,int gripX,int gripY,double angle,double scale){
        if(image==null)return;
        var reader=image.getPixelReader();
        double a=cos(angle)/scale,b=sin(angle)/scale;
        int radius=(int)ceil(scale*60);
        for(int j=-radius;j<=radius;j++)for(int i=-radius;i<=radius;i++){
            int u=q(gripX+i*a+j*b),v=q(gripY+j*a-i*b);
            if(u<0||u>=48||v<0||v>=48)continue;
            int c=reader.getArgb(u,v);
            if((c>>>24)>127)box(x+i,y+j,1,1,c);
        }
    }
    private static int bowLimbCropStartExcludingStringAndArrow(int limbRowOffsetFromCenter){
        return max(10,31-limbRowOffsetFromCenter*5/6);
    }
    private void bow(Image image,int x,int y,int pull,int color,boolean loaded){
        var reader=image.getPixelReader();
        for(int sign:new int[]{-1,1}){
            line(x-18,y+sign*22,pull,y,1,WHITE);
            line(x,y,x-2,y+sign*10,5,INK);
            line(x+1,y,x-1,y+sign*10,2,color);
            for(int j=5;j<24;j++)for(int i=bowLimbCropStartExcludingStringAndArrow(j);i<39;i++){
                int c=reader.getArgb(i,23+sign*j);
                if((c>>>24)>127)box(x+i-33,y+sign*j,1,1,c);
            }
            star(x-18,y+sign*22,1,color);
        }
        if(loaded)arrow(pull+37,y,color);
        fist(pull,y);
    }
    private void arrow(int x,int y,int color){
        box(x-37,y-1,37,3,INK);box(x-37,y,37,1,WHITE);
        for(int s:new int[]{-1,1}){
            line(x-6,y+s*4,x,y,2,color);line(x-36,y+s*3,x-32,y,2,color);
        }
        star(x,y,1,WHITE);
    }
    private void fist(int x,int y){
        box(x-3,y-3,7,7,INK);box(x-2,y-2,5,5,0xd56b44);
        box(x-2,y-2,5,3,SKIN);box(x-1,y-2,3,1,WHITE);
    }
    private void hero(int x,String type,String weapon,String armor,double t,double wind,double swing,
                      double run,double hurt,boolean loaded){
        boolean archer=type.equals("Archer"), mage=type.equals("Mage");
        int cloth=archer?0x109d91:mage?0x8850cb:0x5776ad;
        int dark=archer?0x105365:mage?0x422773:0x2a365c;
        origin(x,84);
        oval(1,0,24,2,0x26142c);
        for(int side:new int[]{-1,1}){
            int foot=side*(8+q(run*6))-3;
            line(side*5-3,-15,foot,-6,7,INK);box(foot-1,-6,11,6,INK);
            box(foot,-8,6,5,0x804046);box(foot,-6,6,1,GOLD);box(foot+4,-3,4,1,0xb16450);
        }
        origin(x+q(-3*wind+4*swing-4*hurt),84+q(sin(t*3)+2*wind+2*hurt));
        for(int i=0;i<34;i++){
            int y=q(-31+sin(i*.2+t*5)*2+i*(.27-run*.39));
            box(-i-5,y,1,7-i/6,0x971937);box(-i-5,y,1,2,RED);
        }
        if(mage){
            poly(INK,-9,-27,8,-29,12,-6,-20,-5);
            poly(dark,-8,-23,6,-26,9,-9,-16,-8);
            line(-16,-9,8,-10,2,GOLD);
        }
        Image held=JournalArt.itemImage(weapon);
        boolean bow=held!=null&&weapon.endsWith("_BOW");
        if(bow)for(int i=0;i<3;i++){
            int u=-15-i*3;
            line(u,-40+i*2,u+8,-18,2,INK);line(u,-39+i*2,u+8,-18,1,GOLD);
            box(u-1,-41+i*2,4,4,MINT);
        }
        box(-10,-32,21,20,INK);box(-8,-29,17,15,dark);box(-4,-29,11,12,cloth);
        box(-9,-17,18,3,0x723741);box(-1,-17,4,3,GOLD);
        gear(JournalArt.itemImage(armor),0,-22,24,24,0,.64);
        oval(-1,-42,15,14,INK);oval(-2,-43,13,11,dark);oval(1,-42,12,11,cloth);
        box(-5,-45,19,15,INK);box(-3,-43,15,12,0xe58a57);box(-1,-40,13,9,SKIN);
        box(-5,-44,5,10,0x743444);box(-6,-41,3,5,SKIN);
        for(int i:new int[]{3,11}){
            box(i,-40,3,6,INK);box(i,-40,1,2,WHITE);
        }
        box(1,-43,5,2,0x762e32);box(5,-42,2,2,0x762e32);
        if(archer){
            box(-10,-51,12,2,MINT);box(-5,-49,13,2,0x63d7ad);
            box(-15,-44,4,11,dark);box(-16,-34,8,6,INK);
            poly(0x146476,-14,-46,-3,-54,13,-46,-5,-45,-10,-33);
            line(-5,-48,12,-46,1,MINT);
        }else if(mage){
            poly(INK,-22,-43,-14,-49,-9,-62,-18,-66,0,-68,13,-49,21,-44,18,-42);
            poly(dark,-16,-46,-6,-61,-12,-65,-1,-65,11,-48,16,-45);
            poly(cloth,-6,-63,-1,-65,10,-49,4,-50);
            box(-13,-50,24,3,GOLD);box(-19,-46,36,2,cloth);star(1,-49,3,MINT);
            line(-5,-42,-11,-32,4,0xf7dfff);
        }else{
            poly(INK,-13,-46,-19,-60,-9,-55,-4,-64,1,-56,10,-59,14,-47);
            poly(0x992338,-12,-48,-16,-57,-8,-52,-4,-60,1,-53,9,-56,12,-48);
            line(-12,-48,12,-48,4,0x879bbb);box(-8,-48,18,1,WHITE);
            box(-12,-46,6,11,0x56658a);box(-10,-46,2,9,0xc0d5df);star(4,-47,3,GOLD);
        }
        box(-10,-32,22,5,0x9e1e39);box(-7,-32,19,2,RED);box(-4,-32,8,1,0xff8552);
        int gx=(bow?34:held!=null?26:22)+q(4*wind+8*swing),gy=-24+q(4*swing-6*wind*(bow?0:1));
        line(8,-26,gx-2,gy-2,6,INK);line(9,-25,gx-2,gy-1,3,cloth);
        box(gx-6,gy-2,3,5,GOLD);
        if(bow)bow(held,gx,gy,gx-18-q(10*wind),tint(weapon),loaded);
        else{
            if(held!=null){
                boolean staff=weapon.endsWith("_STAFF");
                gear(held,gx,gy,staff?16:9,staff?31:38,
                    staff?-.65-.22*wind+.73*swing:-.27-1.0*wind+1.32*swing,staff?1.12:.93);
            }
            fist(-8,-21);
        }
        fist(gx,gy);
    }

    private void dragon(int x,double t,double hurt,double fire,double lunge){
        int flap=q(6*sin(t*3)),lift=q(2*sin(t*3));
        int plum=0x481630,shade=0x841b38,scale=0xb52739,hot=0xff833b;
        origin(x,84+lift);
        for(int j=0;j<63;j++){
            int y=-16+q(8*sin(j*.078-t*2)),r=10-j/7;
            box(j+7,y-r,1,r*2+1,INK);box(j+7,y-r+1,1,r*2-2,scale);
            box(j+7,y-r+1,1,1,RED);
            if(j%7<3)box(j+7,y-r-3,1,4,hot);
        }
        int peak=-73+flap;
        poly(INK,-18,-37,2,peak+7,21,peak,17,peak+8,36,peak+9,58,-31,44,-38,34,-22,18,-33,7,-19);
        poly(shade,-15,-38,3,peak+9,17,peak+3,13,peak+11,34,peak+11,53,-36,43,-41,33,-26,19,-37,8,-23);
        poly(plum,-6,-40,14,peak+12,8,-26,18,-40,30,-32,17,peak+12,39,-42,34,-30,32,-31,15,peak+15);
        line(-15,-40,3,peak+9,2,RED);line(3,peak+9,17,peak+3,2,hot);
        line(15,peak+10,34,peak+11,2,RED);line(34,peak+11,53,-36,1,hot);
        for(int j=0;j<4;j++)poly(INK,-14+j*10,-37,-5+j*10,-49+j*3,-5+j*10,-33);
        oval(3,-23,27,21,INK);oval(3,-23,24,19,shade);oval(9,-24,16,14,scale);
        for(int i=0;i<6;i++)line(4+i*3,-35+i%2*6,7+i*3,-33+i%2*6,2,RED);
        int neck=q(10*hurt-9*fire-6*lunge);
        line(-27+neck,-46,-10,-26,21,INK);line(-25+neck,-45,-9,-26,17,scale);
        oval(-9,-21,14,16,0xf2613d);
        for(int j=0;j<4;j++)box(-21,-30+j*6,18+j,2,0x9e2b32);
        line(-21,-31,-20,-19,2,hot);
        for(int foot:new int[]{-21,14}){
            origin(x+foot,84);
            oval(0,-10,10,11,INK);box(-11,-10,21,10,INK);oval(0,-11,8,8,shade);
            box(-7,-16,10,3,scale);box(-6,-16,6,1,RED);
            for(int j=-9;j<=3;j+=6){box(j,-6,4,5,GOLD);box(j,-6,3,2,WHITE);}
        }
        origin(x-52+neck,16+lift+q(5*fire-4*hurt));
        int jaw=q(7*fire+3*lunge);
        poly(INK,9,19,28,15,37,22,22,33+jaw,8,32+jaw,4,27+jaw,17,25+jaw);
        poly(scale,7,28+jaw,21,26+jaw,31,21,21,31+jaw,10,30+jaw);
        line(9,28+jaw,20,27+jaw,2,hot);
        if(fire>0)oval(17,23,11,q(2+fire*6),fire>.55?GOLD:RED);
        for(int i=0;i<2;i++)poly(WHITE,10+i*7,27+jaw,14+i*7,22+jaw,14+i*7,27+jaw);
        poly(INK,17,14,26,3,31,8,48,-1,40,8,51,9,42,15,58,21,46,21,55,29,33,25,26,29);
        poly(shade,31,11,46,10,39,15,51,19,40,19,47,25,30,21);
        poly(hot,26,11,44,2,36,10,28,14);poly(WHITE,27,10,44,2,33,10);
        poly(INK,0,16,10,9,13,12,17,4,21,9,24,4,32,10,39,17,34,17,39,23,29,21,21,25,11,22,0,22);
        poly(scale,2,16,10,12,15,16,19,9,27,9,34,16,28,15,35,20,27,18,20,22,3,20);
        poly(INK,14,14,30,9,25,16,21,18);
        poly(GOLD,16,14,28,11,24,15,20,16);box(22,13,2,3,INK);
        line(15,12,24,8,2,hot);line(3,16,10,13,2,hot);box(5,17,4,2,INK);
        for(int i=0;i<3;i++)poly(WHITE,3+i*7,21,8+i*7,21,5+i*7,27-i);
        line(31,13,42,11,1,RED);
    }
    private void slime(int x,double t,double strike,double hit,boolean heal){
        int bounce=q(5*sin(5*t)+6*hit),h=20+bounce,w=30-bounce;
        int y=84-q(22*sin(PI*strike));
        origin(x,y);
        oval(0,-h,w,h,INK);oval(0,-6,w+4,6,INK);
        oval(0,-h,w-2,h-2,0x116f76);oval(0,-7,w+2,5,0x116f76);
        oval(-2,-h-3,w-6,h-6,0x14bb9e);oval(-3,-h-6,w-9,h-9,0x50e3ab);
        oval(-9,-2*h+7,6,2,WHITE);box(1,-2*h+4,4,3,MINT);
        for(int i:new int[]{-16,0}){
            box(i,-h,5,8,INK);box(i,-h,2,2,WHITE);box(i-4,-h+8,6,2,0xff9581);
        }
        box(-9,-h+8,6,2,INK);
        if(heal)for(int i=0;i<7;i++){
            int u=i*11-34,v=-10-(int)((t*54+i*17)%53);
            box(u-3,v,8,2,MINT);box(u,v-3,2,8,WHITE);
        }
    }
    private void goblin(int x,double t,double strike,double hit,boolean critical){
        origin(x,84);
        for(int i:new int[]{-15,5}){box(i,-16,10,16,INK);box(i-3,-6,13,6,INK);box(i,-6,9,3,0x97513c);}
        origin(x+q(7*hit-5*strike),84+q(2*sin(4*t)-9*strike));
        oval(0,-23,17,15,INK);oval(0,-23,14,13,0x874232);
        box(-14,-21,28,4,INK);box(-7,-22,6,6,GOLD);
        poly(INK,-17,-42,-28,-54,-14,-50,15,-51,34,-59,27,-43,12,-37);
        poly(0x84b63a,14,-48,30,-55,25,-45,13,-41);
        poly(0x446b36,18,-46,27,-52,23,-46);
        oval(-2,-44,20,16,INK);oval(-2,-44,18,14,0x447538);oval(-6,-45,14,13,0x8cc440);
        poly(INK,-18,-55,-10,-67,-8,-60,4,-71,3,-63,14,-66,9,-55);
        poly(RED,-14,-56,-9,-61,-9,-58,1,-66,0,-60,10,-63,6,-55);
        box(-21,-56,34,5,0xad253b);box(-19,-56,28,2,RED);
        for(int i:new int[]{-19,-5}){
            box(i,-47,9,6,INK);box(i+1,-46,6,4,GOLD);box(i+2,-46,2,4,INK);
        }
        line(-20,-51,-12,-48,3,INK);line(-6,-48,5,-52,3,INK);
        box(-17,-37,20,4,INK);
        for(int i:new int[]{-16,-2})poly(WHITE,i,-34,i-2,-41,i+4,-34);
        oval(13,-29,7,7,INK);oval(13,-29,5,5,0xa95031);star(13,-29,2,GOLD);
        int u=-24-q(9*strike),v=-25-q(4*strike);
        line(-14,-24,u,v,6,INK);
        poly(INK,u+3,v-4,u-20,v-33,u-17,v-12,u-4,v);
        poly(critical?RED:0x9eacc8,u,v-5,u-18,v-28,u-15,v-13,u-5,v-3);
        line(u-18,v-28,u-15,v-13,2,WHITE);line(u-9,v,u+4,v-9,3,GOLD);fist(u,v);
    }

    private void burst(int x,int y,double age,int color){
        if(age<0||age>=1)return;
        for(int i=0;i<16;i++){
            double r=(14+i%5*5)*age;
            int u=q(r*cos(i*2.4)),v=q(r*sin(i*2.4));
            line(x+u,y+v,x+q(u*age),y+q(v*age),i%3==0?2:1,i%2==0?color:WHITE);
        }
        star(x,y,q(12*(1-age)),WHITE);
    }
    private void breath(double p,double t,int mouth){
        int end=q(mouth-(mouth-99)*ramp(p,.63,.82));
        for(int x=end;x<=mouth;x++){
            double f=(mouth-x)/(double)(mouth-99);
            int y=q(41+17*f+sin(30*t+x*.19)*f*3);
            int r=q((3+11*f+f*3*sin(x*.39+t*42))*ramp(p,.95,.82));
            if(r<1)continue;
            box(x,y-r,1,r*2,RED);box(x,y-r*2/3,1,r*4/3,GOLD);box(x,y-r/3,1,r*2/3,WHITE);
            if(x%7==0)box(x,y-r-3-x%5,3,2,GOLD);
        }
    }

    void draw(GraphicsContext g,String hero,String weaponId,String armorId,String boss,String action,
              String response,double seconds,double progress){
        g.save();
        try{
            double p=action.equals("IDLE")?0:unit(progress);
            boolean skill=action.equals("SKILL"),attack=skill||action.equals("ATTACK");
            boolean heal=response.equals("Regenerasi"),fire=response.equals("Fire Breath");
            boolean critical=response.equals("Serangan Kritis"),rage=response.equals("Serangan Marah");
            boolean counter=!response.isEmpty()&&!heal;
            boolean bow=weaponId.endsWith("_BOW"),staff=weaponId.endsWith("_STAFF");
            boolean melee=attack&&!bow&&!staff;
            double wind=attack?pulse(p,0,.165,.23):0;
            double swing=attack?pulse(p,.18,.36,.51):0;
            double dash=melee?pulse(p,.16,.36,.54):0;
            double hit=attack?pulse(p,.35,.4,.54):0;
            double strike=counter&&!fire?pulse(p,.57,.82,1):0;
            double hurt=counter?pulse(p,.81,.86,1):0;
            double flame=fire?pulse(p,.47,.72,.96):0;
            int target=boss.equals("Dragon")?267:288;
            int x=76+q((target-128)*dash-8*hurt-4*wind),b=304+q(9*hit-(boss.equals("Dragon")?154:174)*strike);
            int color=tint(weaponId);
            int magic=switch(hero){case "Archer" -> MINT;case "Mage" -> PURPLE;default -> GOLD;};
            sunset(seconds);
            origin(b,84);oval(0,0,boss.equals("Dragon")?47:31,3,0x26142c);
            switch(boss){
                case "Dragon" -> dragon(b,seconds,hit,flame,strike);
                case "Goblin" -> goblin(b,seconds,strike,hit,critical);
                default -> slime(b,seconds,strike,hit,heal&&p>.47&&p<.97);
            }
            hero(x,hero,weaponId,armorId,seconds,wind,swing,dash,hurt,attack&&p<.2);
            origin(0,0);
            if(attack&&p>=.2&&p<.37){
                double f=ramp(p,.2,.36);
                int u=q(124+(target-124)*f),v=q(60-12*sin(f*PI));
                if(melee){
                    for(int i=0;i<32;i++){
                        double a=f*2.4-1.5-i*.036;
                        box(x+23+q(40*cos(a)),54+q(37*sin(a)),3,3,i<9?WHITE:color);
                    }
                }else{
                    line(u-35,v+3,u,v,3,color);
                    if(bow)arrow(u,v,color);
                    else{oval(u,v,8,8,color);star(u,v,10,WHITE);}
                }
            }
            if(skill&&p>.08&&p<.53){
                int u=x+25+q((target-x-25)*ramp(p,.2,.36));
                switch(hero){
                    case "Archer" -> {line(u-39,59,u,59,2,magic);line(u-10,52,u,59,2,magic);line(u-10,66,u,59,2,magic);}
                    case "Mage" -> {for(int j=0;j<7;j++)star(u+q(14*cos(j*.9+p*20)),55+q(14*sin(j*.9+p*20)),3,magic);}
                    default -> {if(p>.3)line(243,77,290,27,4,magic);}
                }
            }
            if(attack)burst(target,54,(p-.36)/.18,skill?magic:color);
            if(action.equals("USE_ITEM")&&p<.54){
                for(int j=0;j<6;j++)star(x-27+j*11,74-(int)((67*p+j*19)%63),3,MINT);
            }
            if(fire&&p>.63&&p<.95)breath(p,seconds,b-46);
            if(action.equals("DEFEND")&&p>.05&&p<.98){
                int u=x+36;
                for(int j=-25;j<=25;j++){
                    int i=u+q(10*cos(j*.062));
                    box(i,54+j,3,1,0x49baff);box(i+2,54+j,1,1,WHITE);
                }
                star(u+11,54,5,MINT);
            }
            if(counter){
                if((critical||rage)&&p>.74&&p<.91)line(83,76,144,28,4,RED);
                burst(99,57,(p-.82)/.18,fire||critical||rage?RED:GOLD);
            }
            frame.getPixelWriter().setPixels(0,0,W,H,PixelFormat.getIntArgbInstance(),pixels,0,W);
            g.setImageSmoothing(false);
            g.drawImage(frame,0,0);
        }finally{g.restore();}
    }
}
