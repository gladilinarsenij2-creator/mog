import java.nio.file.*;
import java.lang.classfile.*;
import java.lang.classfile.instruction.*;
import java.lang.constant.*;
import static java.lang.constant.ConstantDescs.*;

/** Reuse the shipped Aura menus, their buttons, input mappings and animations. Build time only. */
public class MenuHooks {
    static final String core="dev.mog.client.core.";
    static final ClassDesc season=ClassDesc.of(core+"SeasonMenu");
    public static void main(String[] args)throws Exception{
        var cf=ClassFile.of();
        for(String file:args){
            Path p=Path.of(file);byte[] bytes=Files.readAllBytes(p);
            boolean title=file.endsWith("TitleGui.class");
            if(new String(bytes,java.nio.charset.StandardCharsets.ISO_8859_1).contains("dev/mog/client/core/"+(title?"SeasonMenu":"Expedition"))) continue;
            int[] edits={0};
            byte[] patched=cf.transformClass(cf.parse(bytes),(b,e)->{
                if(e instanceof MethodModel m&&m.methodName().equalsString("render")){
                    b.transformMethod(m,MethodTransform.transformingCode((c,i)->{
                        if(title&&i instanceof InvokeInstruction call && call.owner().asInternalName().equals("dev/mog/client/core/Backdrop")&&call.name().equalsString("draw")){
                            c.invokestatic(season,"draw",call.typeSymbol());edits[0]++;
                        }else{
                            if(!title&&i instanceof ReturnInstruction){
                                c.aload(1).iload(2).iload(3).invokestatic(ClassDesc.of(core+"Expedition"),"pause",MethodTypeDesc.of(CD_void,ClassDesc.of(core+"Gx"),CD_int,CD_int));edits[0]++;
                            }
                            c.with(i);
                        }
                    }));
                }else if(title&&e instanceof MethodModel m&&m.methodName().equalsString("click")){
                    b.transformMethod(m,MethodTransform.transformingCode(new CodeTransform(){
                        public void atStart(CodeBuilder c){
                            c.dload(1).dload(3).invokestatic(season,"click",MethodTypeDesc.of(CD_boolean,CD_double,CD_double))
                              .ifThen(x->x.aconst_null().areturn());edits[0]++;
                        }
                        public void accept(CodeBuilder c,CodeElement i){c.with(i);}
                    }));
                }else b.with(e);
            });
            if(edits[0]!=(title?2:1)||!cf.verify(patched).isEmpty())throw new Exception("Incompatible menu "+p);
            Files.write(p,patched);
        }
    }
}
