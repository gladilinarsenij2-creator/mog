package dev.mog.client.core;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.HexFormat;
import java.security.MessageDigest;
import java.util.jar.*;
import javax.tools.ToolProvider;
import static org.junit.jupiter.api.Assertions.*;

public class StudioTest {
    @Test void injectsSkyOnlyIntoCompatibleStages(){
        String vertex="out float cylindricalVertexDistance;\nvoid main() { gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0); }";
        String fragment="in float cylindricalVertexDistance;\nvoid main() { fragColor = apply_fog(ColorModulator, FogSkyEnd); }";
        String night=NightSky.shader(fragment);
        assertTrue(night.contains("hitSkyColor(fragColor.rgb, ColorModulator.rgb, hitDome)"));
        assertTrue(NightSky.shader(vertex).contains("out vec3 hitDome;"));
        assertEquals(night,NightSky.shader(night));
        assertEquals("void main() {}",NightSky.shader("void main() {}"));
    }

    @Test void leavesOtherPipelinesUntouched(){
        String custom="void main() { gl_Position = vec4(0.); }";
        assertEquals(custom,PrismTint.inject(custom));
        assertEquals(-1,PrismTint.sample(0));
    }
    @Test void insertsShaderOnce(){
        String src="in vec4 Color;\nin vec3 Normal;\nin vec3 Position;\nin vec2 UV0;\nvoid main() {\nvertexColor = Color;\n}";
        String out=PrismTint.inject(src);
        assertTrue(out.contains("vec3 hitHsl("));
        assertTrue(out.contains("vertexColor = hitColor;"));
        assertTrue(out.contains("hitSurface(Color, Normal, Position, UV0)"));
        assertEquals(out,PrismTint.inject(out));
    }
    @Test void approvedExtensionLifecycle(@TempDir Path dir)throws Exception{
        Path source=dir.resolve("Example.java"),jar=dir.resolve("test.jar"),allow=dir.resolve("allowed.sha256");
        String property="hit.test.plugin";
        Files.writeString(source,"""
            public final class Example implements dev.mog.client.core.StudioExtension {
                public void start(){System.setProperty("hit.test.plugin","started");}
                public void onProfile(String p){System.setProperty("hit.test.plugin",p);}
                public void close(){System.setProperty("hit.test.plugin","closed");}
            }
            """);
        String cp=Path.of(StudioExtension.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toString();
        assertEquals(0,ToolProvider.getSystemJavaCompiler().run(null,null,null,"-proc:none","-cp",cp,source.toString()));
        try(var out=new JarOutputStream(Files.newOutputStream(jar))){
            out.putNextEntry(new JarEntry("Example.class"));Files.copy(dir.resolve("Example.class"),out);
            out.putNextEntry(new JarEntry("META-INF/services/dev.mog.client.core.StudioExtension"));out.write("Example\n".getBytes());
        }
        try{
            StudioPlugins.sync(dir);
            assertNull(System.getProperty(property));
            Files.writeString(allow,"0".repeat(64)+"  test.jar\n");
            StudioPlugins.sync(dir);
            assertNull(System.getProperty(property));
            String digest=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(jar)));
            Files.writeString(allow,digest+"  test.jar\n");
            StudioPlugins.sync(dir);
            assertEquals("started",System.getProperty(property));
            StudioPlugins.changed("Practice");
            StudioPlugins.sync(dir);
            assertEquals("Practice",System.getProperty(property));
            Files.delete(allow);
            StudioPlugins.sync(dir);
            assertEquals("closed",System.getProperty(property));
        }finally{Files.deleteIfExists(allow);StudioPlugins.sync(dir);System.clearProperty(property);}
    }
}
