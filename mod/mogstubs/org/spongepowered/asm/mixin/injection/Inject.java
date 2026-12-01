package org.spongepowered.asm.mixin.injection;
import java.lang.annotation.*;
@Retention(RetentionPolicy.CLASS) @Target(ElementType.METHOD)
public @interface Inject { String[] method() default {}; At[] at(); boolean cancellable() default false; int require() default -1; boolean remap() default true; }
