import java.nio.file.*;
import java.lang.classfile.*;
import java.lang.classfile.instruction.*;
import java.lang.constant.*;
import java.util.*;
import static java.lang.constant.ConstantDescs.*;

/** Build-time extension of the launcher-owned Studio classes. */
public class GlassHooks {
    static final String pkg="dev.mog.client.core.";
    static final ClassDesc gui=ClassDesc.of(pkg+"PulseGui"),menu=ClassDesc.of(pkg+"GlassMenu"),art=ClassDesc.of(pkg+"GlassArt"),gx=ClassDesc.of(pkg+"Gx");
    static final Set<String> input=Set.of("render","click","dragged","released","scrolled","key","chr","closed");
    public static void main(String[] args)throws Exception{
        var cf=ClassFile.of();
        for(String file:args){
            Path p=Path.of(file);byte[] bytes=Files.readAllBytes(p);
            String owner=p.getFileName().toString().split("\\.")[0];
            boolean studioTick=owner.equals("StudioTick");
            boolean panel=owner.equals("PulseGui");
            boolean title=owner.equals("TitleGui");
            if(new String(bytes,java.nio.charset.StandardCharsets.ISO_8859_1).contains("dev/mog/client/core/"+(studioTick?"GlassLive":panel?"GlassMenu":title?"GlassFront":"GlassArt")))continue;
            int[] changed={0};
            boolean restyle=Set.of("TitleGui","PauseGui","SeasonMenu","Expedition","Loadout").contains(owner);
            byte[] updated=cf.transformClass(cf.parse(bytes),(b,e)->{
                if(!(e instanceof MethodModel m)){b.with(e);return;}
                String k=m.methodName().stringValue();
                if(studioTick&&k.equals("hit$config")){
                    changed[0]++;
                    b.transformMethod(m,MethodTransform.transformingCode(new CodeTransform(){
                        public void atStart(CodeBuilder c){
                            c.invokestatic(ClassDesc.of(pkg+"GlassLive"),"tick",MethodTypeDesc.of(CD_void));
                        }
                        public void accept(CodeBuilder c,CodeElement i){c.with(i);}
                    }));
                    return;
                }
                if(title && (k.equals("render")||k.equals("click"))){
                    changed[0]++;
                    var front=ClassDesc.of(pkg+"GlassFront");var titleClass=ClassDesc.of(pkg+"TitleGui");
                    b.transformMethod(m,MethodTransform.transformingCode(new CodeTransform(){
                        public void atStart(CodeBuilder c){
                            c.aload(0);
                            if(k.equals("render")){
                                c.aload(0).getfield(titleClass,"version",CD_String).aload(1).iload(2).iload(3)
                                .invokestatic(front,"render",MethodTypeDesc.of(CD_boolean,titleClass,CD_String,gx,CD_int,CD_int))
                                .ifThen(x->x.return_());
                            }else{
                                c.invokestatic(front,"active",MethodTypeDesc.of(CD_boolean,titleClass))
                                 .ifThen(x->x.dload(1).dload(3).invokestatic(front,"click",
                                     MethodTypeDesc.of(ClassDesc.of(pkg+"TitleGui$Act"),CD_double,CD_double)).areturn());
                            }
                        }
                        public void accept(CodeBuilder c,CodeElement i){c.with(i);}
                    }));
                    return;
                }
                if(restyle){
                    b.transformMethod(m,MethodTransform.transformingCode((c,i)->{
                        if(i instanceof InvokeInstruction call&&call.owner().asInternalName().equals("dev/mog/client/core/Gx")&&call.name().equalsString("round")){
                            c.invokestatic(art,"round",call.typeSymbol().insertParameterTypes(0,gx));changed[0]++;
                        }else c.with(i);
                    }));
                    return;
                }
                if(panel&&k.equals("<init>")){
                    changed[0]++;
                    b.transformMethod(m,MethodTransform.transformingCode((c,i)->{
                        if(i instanceof ReturnInstruction){
                            c.aload(0).aload(1);
                            if(m.methodTypeSymbol().parameterCount()==2)c.aload(2);else c.aconst_null();
                            c.invokestatic(menu,"open",MethodTypeDesc.of(CD_void,gui,ClassDesc.of("java.lang.Runnable"),CD_Object));
                        }
                        c.with(i);
                    }));return;
                }
                if(panel?!input.contains(k):!(owner.equals("Brand")&&k.equals("loading")||owner.equals("Plates")&&k.equals("card")||owner.equals("Labels")&&k.equals("effects"))){b.with(e);return;}
                changed[0]++;
                b.transformMethod(m,MethodTransform.transformingCode(new CodeTransform(){
                    public void atStart(CodeBuilder c){
                        var t=m.methodTypeSymbol();
                        int slot=0;
                        if(panel){c.aload(0);slot++;}
                        for(var d:t.parameterList()){
                            if(d.equals(CD_double)){c.dload(slot);slot+=2;}
                            else if(d.equals(CD_int))c.iload(slot++);
                            else if(d.equals(CD_float))c.fload(slot++);
                            else c.aload(slot++);
                        }
                        if(panel)t=t.insertParameterTypes(0,gui);
                        if(k.equals("closed")){c.invokestatic(menu,k,t);return;}
                        c.invokestatic(panel?menu:art,k,t.changeReturnType(CD_boolean));
                        if(t.returnType().equals(CD_void))c.ifThen(x->x.return_());
                        else c.ifThen(x->x.iconst_1().ireturn());
                    }
                    public void accept(CodeBuilder c,CodeElement i){c.with(i);}
                }));
            });
            if((restyle?changed[0]<1:changed[0]!=(panel?10:1))||!cf.verify(updated).isEmpty())throw new Exception("Incompatible UI "+p+" "+changed[0]+" "+cf.verify(updated));
            Files.write(p,updated);
        }
    }
}
