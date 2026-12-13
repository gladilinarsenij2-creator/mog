import java.lang.classfile.*;
import java.lang.classfile.instruction.*;
import java.lang.constant.*;
import java.nio.file.*;
import static java.lang.constant.ConstantDescs.*;

public class Extend {
    static final String ROOT = "dev.mog.client.core.";
    static final ClassDesc HUD = ClassDesc.of(ROOT+"HitHud"), GX = ClassDesc.of(ROOT+"Gx"), FX = ClassDesc.of(ROOT+"Features");
    public static void main(String[] args) throws Exception {
        var api = ClassFile.of();
        for (String name : new String[]{"Modules","Features","Plates","MenuView","Brand","Cross","WorldFx","SelfNameMixin","SmoothText","PvpVisuals","PulseGui"}) {
            String file = "dev/mog/client/"+(name.equals("SelfNameMixin")?"mixin/":"core/")+name+".class";
            ClassModel original = api.parse(Path.of(args[0], file));
            int[] changes = {0};
            byte[] updated = api.transformClass(original, (builder, element) -> {
                if (element instanceof MethodModel method) {
                    String key = name+"."+method.methodName().stringValue();
                    ClassDesc fx=ClassDesc.of(ROOT+"ReviewFx");
                    var lab=ClassDesc.of(ROOT+"Labels");
                    if(key.equals("PvpVisuals.headPlate")){
                        changes[0]++;
                        builder.withMethodBody(method.methodName(),method.methodType(),method.flags().flagsMask(),c->c.aload(0).invokestatic(lab,"draw",MethodTypeDesc.of(CD_void,GX)).return_());
                        return;
                    }
                    if(key.equals("SelfNameMixin.mog$selfName") || key.equals("SmoothText.draw") || key.equals("Features.render")){
                        if(!name.equals("Features")) changes[0]++;
                        var cir=ClassDesc.of("org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable");
                        builder.transformMethod(method, MethodTransform.transformingCode((c,e)->{
                            if(name.equals("SelfNameMixin") && e instanceof ReturnInstruction)
                                c.aload(1).aload(4).invokevirtual(cir,"getReturnValueZ",MethodTypeDesc.of(CD_boolean))
                                .invokestatic(lab,"hide",MethodTypeDesc.of(CD_boolean,CD_Object,CD_boolean))
                                .ifThen(b->b.aload(4).getstatic(CD_Boolean,"FALSE",CD_Boolean).invokevirtual(cir,"setReturnValue",MethodTypeDesc.of(CD_void,CD_Object)));
                            if(name.equals("Features") && e instanceof InvokeInstruction i && i.name().equalsString("render") && i.owner().asSymbol().equals(ClassDesc.of(ROOT+"Snow"))){
                                c.with(e).aload(0).invokestatic(lab,"effects",MethodTypeDesc.of(CD_void,GX));return;
                            }
                            if(name.equals("SmoothText") && e instanceof ConstantInstruction k && Integer.valueOf(40).equals(k.constantValue()))c.loadConstant(140);
                            else c.with(e);
                            if(name.equals("SmoothText") && e instanceof InvokeInstruction i && i.name().equalsString("pxScale"))
                                c.invokestatic(lab,"sample",MethodTypeDesc.of(CD_float,CD_float));
                        }));
                        return;
                    }
                    if (key.equals("Features.tick") || key.equals("Features.onAttack") || key.equals("Cross.rects")
                        || key.equals("Brand.island") || key.equals("WorldFx.trailColor")) {
                        changes[0]++;
                        builder.transformMethod(method, MethodTransform.transformingCode(new CodeTransform(){
                            public void atStart(CodeBuilder c) {
                                switch(key) {
                                    case "Features.tick" -> c.invokestatic(fx,"emit",MethodTypeDesc.of(CD_void));
                                    case "Features.onAttack" -> c.aload(0).invokestatic(lab,"burst",MethodTypeDesc.of(CD_void,CD_Object)).invokestatic(fx,"attacked",MethodTypeDesc.of(CD_void));
                                    case "Brand.island","WorldFx.trailColor" -> {
                                        if (key.equals("Brand.island"))
                                            c.aload(0).iload(1).aload(2).aload(3).iload(4).iload(5).aload(6)
                                                .invokestatic(fx,"island",MethodTypeDesc.of(CD_int,GX,CD_boolean,CD_Object,CD_String,CD_int,CD_int,CD_String));
                                        else
                                            c.aload(0).dload(1).dload(3).getstatic(ClassDesc.of(ROOT+"WorldFx"),"TRAIL_COLORS",CD_int.arrayType())
                                                .invokestatic(fx,"gradient",MethodTypeDesc.of(CD_int,ClassDesc.of(ROOT+"Module"),CD_double,CD_double,CD_int.arrayType()));
                                        var originalPath=c.newLabel();
                                        c.dup().iflt(originalPath).ireturn().labelBinding(originalPath).pop();
                                    }
                                }
                            }
                            public void accept(CodeBuilder c, CodeElement e){
                                if (key.equals("Cross.rects") && e instanceof ReturnInstruction)
                                    c.dup().iload(0).iload(1).iload(2).invokestatic(fx,"reticle",MethodTypeDesc.of(CD_void,ClassDesc.of("java.util.List"),CD_int,CD_int,CD_int));
                                if(key.equals("Features.tick") && e instanceof InvokeInstruction i
                                    && i.owner().asSymbol().equals(ClassDesc.of(ROOT+"Modules")) && i.name().equalsString("on"))
                                    c.invokestatic(fx,"baseParticles",MethodTypeDesc.of(CD_boolean,CD_String));
                                else c.with(e);
                            }
                        }));
                        return;
                    }
                    if(name.equals("PulseGui")){
                        builder.transformMethod(method, MethodTransform.transformingCode((c,e)->{
                            if(key.equals("PulseGui.modules") && e instanceof InvokeInstruction i && i.name().equalsString("text") && i.owner().asSymbol().equals(GX)){
                                c.invokestatic(ClassDesc.of(ROOT+"Sprites"),"action",MethodTypeDesc.of(CD_void,GX,CD_String,CD_int,CD_int,CD_int));return;
                            }
                            if(e instanceof ConstantInstruction k && k.constantValue() instanceof Integer a){
                                int mapped=switch(a){case -11843240->0xff999ab3;case -9474944->0xffacaec6;case -233762538->0xfa141421;case -8626945->0xff966aff;default->a;};
                                if(mapped!=a){changes[0]=1;c.loadConstant(mapped);return;}
                            }
                            c.with(e);
                        }));
                        return;
                    }
                    if (name.equals("MenuView")) {
                        builder.transformMethod(method, MethodTransform.transformingCode((code, ins) -> {
                            if (key.equals("MenuView.sidebar") && ins instanceof InvokeDynamicInstruction dyn
                                    && dyn.typeSymbol().equals(MethodTypeDesc.of(CD_String, CD_int))) {
                                // The original badge reports active modules only. Keep favorites as a count.
                                changes[0]++;
                                code.iload(16).iload(13).invokestatic(HUD,"count",MethodTypeDesc.of(CD_String,CD_int,CD_int,CD_int));
                            } else if (ins instanceof ConstantInstruction k && Integer.valueOf(-10659216).equals(k.constantValue())) {
                                code.loadConstant(0xFFB4C0CE);
                            } else if (ins instanceof ConstantInstruction k && "None".equals(k.constantValue())) {
                                code.loadConstant("—");
                            } else if(ins instanceof ConstantInstruction k && Integer.valueOf(-14935260).equals(k.constantValue())) code.loadConstant(0xff303551);
                            else if(ins instanceof ConstantInstruction k && Integer.valueOf(-15790572).equals(k.constantValue())) code.loadConstant(0xff131522);
                            else code.with(ins);
                        }));
                        return;
                    }
                    if (key.equals("Modules.<clinit>")) {
                        changes[0]++;
                        builder.transformMethod(method, MethodTransform.transformingCode((code, instruction) -> {
                            if (instruction instanceof ReturnInstruction)
                                code.invokestatic(HUD, "register", MethodTypeDesc.of(CD_void));
                            code.with(instruction);
                        }));
                        return;
                    }
                    if (key.equals("Features.armorPlate") || key.equals("Features.targetHud") || key.equals("Plates.card")) {
                        changes[0]++;
                        builder.transformMethod(method, MethodTransform.transformingCode(new CodeTransform(){
                            public void atStart(CodeBuilder c) {
                                c.aload(0);
                                switch (key) {
                                    case "Features.armorPlate" -> c.invokestatic(HUD,"armor",MethodTypeDesc.of(CD_boolean,GX));
                                    case "Features.targetHud" -> c.getstatic(FX,"lastTarget",CD_Object).getstatic(FX,"lastHitAt",CD_long)
                                        .invokestatic(HUD,"target",MethodTypeDesc.of(CD_boolean,GX,CD_Object,CD_long));
                                    default -> c.iload(1).iload(2).iload(3).iload(4)
                                        .invokestatic(HUD,"card",MethodTypeDesc.of(CD_boolean,GX,CD_int,CD_int,CD_int,CD_int));
                                }
                                c.ifThen(b -> b.return_());
                            }
                            public void accept(CodeBuilder c, CodeElement e){ c.with(e); }
                        }));
                        return;
                    }
                }
                builder.with(element);
            });
            if (changes[0] != (name.equals("Features") ? 4 : 1)) throw new IllegalStateException(name);
            Files.createDirectories(Path.of(args[1],file).getParent()); Files.write(Path.of(args[1],file), updated);
        }
    }
}
