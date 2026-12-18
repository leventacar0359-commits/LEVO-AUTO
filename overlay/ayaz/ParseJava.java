import java.nio.file.*;
import java.util.*;
import javax.tools.*;
import com.sun.source.util.JavacTask;
class ParseJava {
 public static void main(String[] args) throws Exception {
  JavaCompiler c=ToolProvider.getSystemJavaCompiler();
  DiagnosticCollector<JavaFileObject> d=new DiagnosticCollector<>();
  try(StandardJavaFileManager m=c.getStandardFileManager(d,null,null)){
   JavacTask task=(JavacTask)c.getTask(null,m,d,List.of("-proc:none"),null,m.getJavaFileObjectsFromStrings(Arrays.asList(args)));
   task.parse();
   for(var x:d.getDiagnostics()) {System.out.println(x); if(x.getKind()==Diagnostic.Kind.ERROR) System.exit(1);}
   System.out.println("PASS: Java source syntax parsed by JDK compiler (not Android compilation).");
  }
 }
}
