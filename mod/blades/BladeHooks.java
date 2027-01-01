import java.nio.file.*;
import java.util.*;
import java.lang.classfile.*;
import java.lang.classfile.instruction.*;
import java.lang.constant.*;
import static java.lang.constant.ConstantDescs.*;

/** Build-time adapters for Hit's existing screen lifecycle and combat callbacks. */
public final class BladeHooks {
    static final ClassDesc desk=owner("BladeDesk"),fx=owner("SwordFrames"),setting=owner("Setting"),gx=owner("Gx");
    static final ClassDesc arr=CD_double.arrayType();
    static ClassDesc owner(String n){return ClassDesc.of("dev.mog.client.core."+n);}
    static MethodTypeDesc type(ClassDesc ret,ClassDesc... args){return MethodTypeDesc.of(ret,args);}
    static final Set<String> all=Set.of("attack","glow","tick","render","click","end","drag","release","style");
    static String action(String name,boolean screen){
        if(!screen)return switch(name){
            case "onAttack"->"attack";case "hitGlowColor"->"glow";case "tick"->"tick";default->"";};
        return switch(name){
            case "extractRenderState","method_25394"->"render";
            case "mouseClicked","method_25402"->"click";
            case "removed","method_25432"->"end";
            case "mouseDragged","method_25403"->"drag";
            case "mouseReleased","method_25406"->"release";
            case "apply"->"style";
            default->"";
        };
    }
    public static void main(String[] args)throws Exception{
        var external=ClassHierarchyResolver.of(
            List.of(ClassDesc.of("net.minecraft.network.chat.Component"),ClassDesc.of("net.minecraft.class_2561"),ClassDesc.of("org.joml.Quaternionfc")),
            Map.of(ClassDesc.of("net.minecraft.client.gui.screens.Screen"),CD_Object,ClassDesc.of("net.minecraft.class_437"),CD_Object));
        var cf=ClassFile.of(ClassFile.ClassHierarchyResolverOption.of(ClassHierarchyResolver.ofResourceParsing(ClassLoader.getSystemClassLoader()).orElse(external)));
        Set<String> done=new HashSet<>();
        for(String file:args){
            Path p=Path.of(file);byte[] bytes=Files.readAllBytes(p);
            boolean screen=file.endsWith("BladeScreen.class");
            var model=cf.parse(bytes);var self=model.thisClass().asSymbol();
            if(new String(bytes,java.nio.charset.StandardCharsets.ISO_8859_1).contains(screen?"dev/mog/client/core/BladeDesk":"dev/mog/client/core/SwordFrames")){
                if(screen)done.addAll(Set.of("render","click","end","drag","release","style"));
                else done.addAll(Set.of("attack","glow","tick"));
                continue;
            }
            byte[] updated=cf.transformClass(model,(b,e)->{
                if(!(e instanceof MethodModel m)){b.with(e);return;}
                String name=m.methodName().stringValue(),k=action(name,screen);
                if(k.isEmpty()){b.with(e);return;}
                boolean mapped=name.startsWith("method_");
                b.transformMethod(m,MethodTransform.transformingCode(new CodeTransform(){
                    public void atStart(CodeBuilder c){
                        switch(k){
                            case "attack"->c.aload(0).invokestatic(fx,"attack",type(CD_void,CD_Object));
                            case "tick"->c.invokestatic(fx,"tick",type(CD_void));
                            case "glow"->c.aload(0).invokestatic(fx,"glow",type(CD_int,CD_Object)).istore(1)
                                .iload(1).ifThen(x->x.iload(1).ireturn());
                            case "end","release"->c.invokestatic(desk,k,type(CD_void));
                            case "drag"->c.aload(1).invokevirtual(m.methodTypeSymbol().parameterType(0),mapped?"comp_4798":"x",type(CD_double))
                                .invokestatic(desk,"drag",type(CD_boolean,CD_double)).ifThen(x->x.iconst_1().ireturn());
                            default->{return;}
                        }
                        done.add(k);
                    }
                    void field(CodeBuilder c,String n,ClassDesc t){c.aload(0).getfield(self,n,t);}
                    public void accept(CodeBuilder c,CodeElement i){
                        if(k.equals("style") && i instanceof FieldInstruction f && f.owner().asSymbol().equals(setting) && f.opcode()==Opcode.GETFIELD && f.name().equalsString("mode")){
                            c.pop().invokestatic(fx,"choice",type(CD_int));done.add(k);return;
                        }
                        c.with(i);
                        if(!(i instanceof StoreInstruction s) || s.slot()!=5 || done.contains(k))return;
                        if(k.equals("render")){
                            c.aload(5).iload(2).iload(3);field(c,"draft",arr);
                            c.getstatic(self,"axis",setting.arrayType());field(c,"code",CD_int);field(c,"bind",CD_int);field(c,"conflict",CD_boolean);
                            c.invokestatic(desk,"render",type(CD_boolean,gx,CD_int,CD_int,arr,setting.arrayType(),CD_int,CD_int,CD_boolean)).ifThen(CodeBuilder::return_);
                            done.add(k);
                        }else if(k.equals("click")){
                            // Route native save, preview and key binding through the original handler, preserving its key mapping logic.
                            c.dload(3).dload(5).aload(1).invokevirtual(m.methodTypeSymbol().parameterType(0),mapped?"method_74245":"button",type(CD_int))
                               .invokestatic(desk,"press",type(CD_boolean,CD_double,CD_double,CD_int)).ifThen(x->x.iconst_1().ireturn());
                            c.dload(3).invokestatic(desk,"nativeX",type(CD_double,CD_double)).dstore(3)
                               .dload(5).invokestatic(desk,"nativeY",type(CD_double,CD_double)).dstore(5);
                            done.add(k);
                        }
                    }
                }));
            });
            var errors=cf.verify(updated);
            if(!errors.isEmpty())throw new IllegalStateException(self+" "+errors);
            Files.write(p,updated);
        }
        if(!all.equals(done))throw new IllegalStateException("Нет точки подключения "+done);
    }
}
