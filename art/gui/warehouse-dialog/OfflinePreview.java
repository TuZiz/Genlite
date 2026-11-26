import java.nio.file.*;
import java.util.*;
import com.hiusers.rafter.compile.*;
import com.hiusers.rafter.authoring.*;
import com.hiusers.rafter.pack.*;
import kotlin210.Unit;
public class OfflinePreview {
 public static void main(String[] args) throws Exception {
  Path root=Path.of(args[0]).toAbsolutePath();
  OfflineChecks checks=new OfflineChecks();
  MenuRepository repo=new MenuRepository(root,s->{checks.script(s);return Unit.INSTANCE;},(a,b,c)->{checks.extension(a,b,c);return Unit.INSTANCE;},s->YamlSource.Companion.decode(s));
  var assets=repo.assets(Map.of());
  var loaded=repo.load(Map.of(),assets);
  for(var d:loaded.getDiagnostics()) System.out.println(d);
  var candidate=loaded.getCandidate();
  if(candidate==null) throw new IllegalStateException("No compiled candidate");
  AuthoringExport.INSTANCE.verify(candidate);
  System.out.println("CONTRACT "+AuthoringExport.INSTANCE.write(root,Map.of(),candidate));
  System.out.println("CHECKS "+checks.report(true));
  Path validation=root.resolve("generate/validation");
  Files.createDirectories(validation);
  Files.writeString(validation.resolve("report.txt"),"Rafter-dialog.jar offline adapter\n"+checks.report(true)+"\nDiagnostics: "+loaded.getDiagnostics());
  for(String page:List.of("home","next","empty")) {
   var scenario=new PreviewScenario(Map.of(),Map.of("selected",page.equals("empty")?"":page.equals("next")?"精炼合金":"机械零件"),Map.of(),Map.of(),Map.of(),null,null,null);
   Path preview=PreviewRenderer.INSTANCE.write(root,candidate,"genlite:warehouse-preview",page,scenario);
   Path saved=root.getParent().resolve("previews").resolve(page);
   Files.createDirectories(saved);
   for(String file:List.of("preview.png","regions.png","report.json"))
    Files.copy(preview.resolve(file),saved.resolve(file),StandardCopyOption.REPLACE_EXISTING);
   System.out.println("PREVIEW "+saved);
  }
  try(var pack=PackBuild.Companion.prepare(root,assets,candidate.getPack())) {
   System.out.println("PACK "+pack.commit(root));
  }
 }
}


