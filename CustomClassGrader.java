import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.*;
import javax.tools.*;
import com.sun.source.tree.*;
import com.sun.source.util.*;

/** CustomClass Part 2: standalone Java 17+ autograder. No Maven, JUnit, or GitHub API. */
public class CustomClassGrader {
    static final String REPO = "CustomClass";
    static final String[] BRANCHES = {"main", "master"};
    static final String[] FOLDERS = {"", "src", "src/main/java", "java", "submission"};
    static final String[] LABELS = {
        "CustomClass repository and two classes", "4 private fields / 2 types in base class",
        "Private field whose type is second class", "No-argument constructor",
        "All-argument constructor", "Partial-argument constructor",
        "Both parameterized constructors assign the referenced object",
        "5 base-class methods; return value and parameter", "Second class has field, constructor, method",
        "All Java files compile together",
        "Named <BaseClass>Tester class exists",
        "Tester creates objects of both classes",
        "Tester calls all three base-class constructors",
        "Both classes override toString() with String output",
        "Tester prints an object using System.out.print/println"
    };
    static final HttpClient HTTP = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(8)).followRedirects(HttpClient.Redirect.NORMAL).build();
    static class Student {
        String name, user, base="", second="", branch="", notes="";
        LinkedHashMap<String,String> files = new LinkedHashMap<>();
        int[] score = new int[LABELS.length];
        List<String> detail = new ArrayList<>();
        int total() { return Arrays.stream(score).sum(); }
    }
    static class Options {
        String roster="usernames.csv", user="", local="";
    }
    static class FieldDef {
        String name, type; boolean isPrivate, isStatic;
        FieldDef(String n,String t,boolean p,boolean s){name=n;type=t;isPrivate=p;isStatic=s;}
    }
    static class ClassDef {
        String name, file; ClassTree tree; List<FieldDef> fields = new ArrayList<>();
        List<MethodTree> ctors = new ArrayList<>(), methods = new ArrayList<>();
        ClassDef(String n,String file){name=n;this.file=file;}
    }
    public static void main(String[] args) throws Exception {
        Options options = readOptions(args);
        List<Student> students = roster(Path.of(options.roster));
        if(!options.user.isBlank()) students.removeIf(s -> !s.user.equalsIgnoreCase(options.user));
        if(students.isEmpty()) { System.err.println("No students to grade."); return; }
        for(int i=0;i<students.size();i++) {
            Student s=students.get(i);
            System.out.printf("[%d/%d] %s (%s)%n", i+1,students.size(),s.name,s.user);
            try { grade(s, options); }
            catch(Exception e) {s.notes="Grader error: "+e.getMessage();}
            System.out.printf("  %s + %s: %d/%d — %s%n",s.base.isBlank()?"(unknown)":s.base,
                s.second.isBlank()?"(unknown)":s.second,s.total(),LABELS.length,s.notes);
        }
        reports(students);
        System.out.println("Done. Open index.html. CSV and TSV reports also created.");
    }
    static Options readOptions(String[] a) {
        Options o=new Options();
        for(int i=0;i<a.length;i++) {
            String key=a[i];
            if(key.equals("--help")) {
                System.out.println("java CustomClassGrader [--csv usernames.csv] [--user username] [--local folder]");
                System.exit(0);
            }
            if(i+1>=a.length) throw new IllegalArgumentException("Missing value for "+key);
            String val=a[++i];
            switch(key){case "--csv" -> o.roster=val; case "--user" -> o.user=val;
                case "--local" -> o.local=val; default -> throw new IllegalArgumentException("Unknown option "+key);}
        }
        return o;
    }
    static List<Student> roster(Path file) throws IOException {
        List<Student> out=new ArrayList<>();
        for(String line:Files.readAllLines(file,StandardCharsets.UTF_8)) {
            String[] col=line.replace("\uFEFF","").split(",",-1);
            if(col.length<2)continue;
            String u=col[1].trim();
            if(u.isEmpty() || u.equalsIgnoreCase("Username") || !u.matches("[A-Za-z0-9-]+"))continue;
            Student s=new Student();s.name=col[0].trim();s.user=u;out.add(s);
        }
        out.sort(Comparator.comparing((Student s)->s.user,String.CASE_INSENSITIVE_ORDER).thenComparing(s->s.user));
        return out;
    }
    static HttpResponse<String> fetch(String url) throws Exception {
        return HTTP.send(HttpRequest.newBuilder(URI.create(url)).header("User-Agent","Mozilla/5.0 (educational Java grading)")
            .timeout(Duration.ofSeconds(15)).GET().build(),HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }
    static List<String> paths(String html) {
        String decoded=html.replace("&quot;","\"").replace("\\\"","\"").replace("\\u002F","/");
        LinkedHashSet<String> found=new LinkedHashSet<>();
        Matcher m=Pattern.compile("\"path\"\\s*:\\s*\"([^\"<>]+?\\.java)\"").matcher(decoded);
        while(m.find())found.add(m.group(1));
        m=Pattern.compile("/[^/\" ]+/[^/\" ]+/blob/(?:main|master)/([\\w./$-]+\\.java)").matcher(decoded);
        while(m.find())found.add(m.group(1));
        found.removeIf(p->p.contains("..") || !p.matches("[\\w./$-]+\\.java"));
        return new ArrayList<>(found);
    }
    static void download(Student s,Options o) throws Exception {
        if(!o.local.isBlank()) {
            Path root=Path.of(o.local,s.user);
            if(!Files.isDirectory(root)){s.notes="Student folder missing: "+root;return;}
            try(var st=Files.walk(root,6)) {
                st.filter(p->Files.isRegularFile(p) && p.toString().endsWith(".java"))
                    .sorted().limit(30).forEach(p->{try{s.files.put(root.relativize(p).toString().replace('\\','/'),Files.readString(p));}
                        catch(IOException ignored){}});
            }
            return;
        }
        String url="https://github.com/"+s.user+"/"+REPO;
        HttpResponse<String> page=fetch(url);
        if(page.statusCode()!=200 || !"github.com".equalsIgnoreCase(page.uri().getHost())){
            s.notes="Repository inaccessible (HTTP "+page.statusCode()+")";return;
        }
        List<String> discovered=new ArrayList<>(paths(page.body()));
        for(String branch:BRANCHES) for(String folder:FOLDERS) if(!folder.isBlank() && discovered.size()<2) {
            try {
                HttpResponse<String> sub=fetch(url+"/tree/"+branch+"/"+folder);
                if(sub.statusCode()==200)for(String p:paths(sub.body()))if(p.startsWith(folder+"/")&&!discovered.contains(p))discovered.add(p);
            } catch(Exception ignored){}
        }
        discovered.sort(Comparator.comparingInt(String::length).thenComparing(Comparator.naturalOrder()));
        // Use one branch for every file; do not mix main and master.
        for(String branch:BRANCHES) {
            LinkedHashMap<String,String> retrieved=new LinkedHashMap<>();
            for(String p:discovered) {
                if(retrieved.size()>=30)break;
                try {
                    HttpResponse<String> raw=fetch("https://raw.githubusercontent.com/"+s.user+"/"+REPO+"/"+branch+"/"+p);
                    if(raw.statusCode()==200 && raw.body().length()<250_000)retrieved.put(p,raw.body());
                } catch(Exception ignored){}
            }
            if(!retrieved.isEmpty()) {s.files=retrieved;s.branch=branch;break;}
        }
        if(s.files.isEmpty())s.notes="No Java sources found on main/master. Ensure files are pushed and public.";
    }
    static void grade(Student s,Options o) throws Exception {
        download(s,o);
        if(s.files.isEmpty())return;
        Path src=Path.of("latest-version",s.user);
        removeTree(src);
        Files.createDirectories(src);
        for(var entry:s.files.entrySet()) {
            Path file=src.resolve(entry.getKey()).normalize();
            if(!file.startsWith(src))continue;
            Files.createDirectories(file.getParent());Files.writeString(file,entry.getValue());
        }
        List<ClassDef> classes=analyze(src,s.files);
        // Determine the base class by the presence of the strongest compositional design,
        // not the alphabetical filename order.
        ClassDef base=null, second=null;
        int max=-1;
        for(ClassDef a:classes)for(ClassDef b:classes)if(a!=b && !a.name.endsWith("Tester") && !b.name.endsWith("Tester")) {
            int weight=0;
            if(hasReference(a,b))weight+=100;
            weight+=Math.min(a.fields.size(),10)*2+Math.min(a.methods.size(),10)+a.ctors.size()*2;
            if(weight>max){max=weight;base=a;second=b;}
        }
        if(base!=null){s.base=base.name;s.second=second.name;}
        else if(!classes.isEmpty())s.base=classes.get(0).name;
        s.score[0]=(classes.size()>=2 && (o.local.isBlank()||Files.isDirectory(Path.of(o.local,s.user))))?1:0;
        if(base!=null) {
            List<FieldDef> fields=new ArrayList<>();
            for(FieldDef f:base.fields)if(!f.isStatic)fields.add(f);
            long priv=fields.stream().filter(f->f.isPrivate).count();
            Set<String> types=new HashSet<>();for(FieldDef f:fields)if(f.isPrivate)types.add(f.type);
            s.score[1]=priv>=4&&types.size()>=2?1:0;
            s.score[2]=hasReference(base,second)?1:0;
            List<MethodTree> noarg=new ArrayList<>(),full=new ArrayList<>(),partial=new ArrayList<>();
            for(MethodTree ctor:base.ctors) {
                int n=ctor.getParameters().size();
                if(n==0)noarg.add(ctor);
                if(n==fields.size() && matchFieldTypes(ctor,fields))full.add(ctor);
                if(n>0 && n<fields.size() && parametersMatchSubset(ctor,fields)
                    && hasTypedParameter(ctor,second.name))partial.add(ctor);
            }
            s.score[3]=!noarg.isEmpty()?1:0;
            s.score[4]=!full.isEmpty() && hasTypedParameter(full.get(0),second.name)?1:0;
            s.score[5]=!partial.isEmpty()?1:0;
            List<String> refFields=new ArrayList<>();
            for(FieldDef f:fields)if(f.isPrivate && f.type.equals(second.name))refFields.add(f.name);
            boolean fullSets=false, partialSets=false;
            for(MethodTree ctor:full)if(assignsReference(ctor,second.name,refFields))fullSets=true;
            for(MethodTree ctor:partial)if(assignsReference(ctor,second.name,refFields))partialSets=true;
            s.score[6]=fullSets&&partialSets?1:0;
            boolean nonvoid=false,param=false;
            for(MethodTree m:base.methods){if(m.getReturnType()!=null&&!m.getReturnType().toString().equals("void"))nonvoid=true;
                if(!m.getParameters().isEmpty())param=true;}
            s.score[7]=base.methods.size()>=5&&nonvoid&&param?1:0;
            s.score[8]=!second.fields.isEmpty()&&!second.ctors.isEmpty()&&!second.methods.isEmpty()?1:0;
            s.detail.add("Base fields: "+fields.size()+" ("+priv+" private; "+types.size()+" private field types)");
            s.detail.add("Base constructors: "+base.ctors.size()+"; methods: "+base.methods.size());
            s.detail.add("Second class: "+second.name+" ("+second.fields.size()+" fields, "+second.ctors.size()+" constructors, "+second.methods.size()+" methods)");
            s.detail.add("Reference assignment: full="+fullSets+", partial="+partialSets);
        }
        if(base!=null && second!=null) {
            ClassDef tester=null;
            for(ClassDef c:classes)if(c.name.equals(base.name+"Tester"))tester=c;
            s.score[10]=tester!=null?1:0;
            s.score[13]=hasUsefulToString(base)&&hasUsefulToString(second)?1:0;
            if(tester!=null) {
                TesterEvidence evidence=checkTester(tester,base,second);
                s.score[11]=evidence.createsBase&&evidence.createsSecond?1:0;
                s.score[12]=evidence.noarg&&evidence.allarg&&evidence.partial?1:0;
                s.score[14]=evidence.printsObject?1:0;
                s.detail.add("Tester constructs: base="+evidence.createsBase+", second="+evidence.createsSecond
                    +"; base no-arg="+evidence.noarg+", all-arg="+evidence.allarg+", partial="+evidence.partial);
                s.detail.add("Tester prints an object: "+evidence.printsObject);
            }
            s.detail.add("toString overrides: base="+hasUsefulToString(base)+", second="+hasUsefulToString(second));
        }
        String compile=compileAll(src,s.files.keySet(),Path.of("grader-build",s.user));
        s.score[9]=compile.equals("OK")?1:0;
        s.notes=compile.equals("OK")?"Compilation OK":"Compilation FAILED: "+compile;
        if(classes.size()<2)s.notes+="; fewer than two classes found";
    }
    static List<ClassDef> analyze(Path root,Map<String,String> sources) throws IOException {
        JavaCompiler compiler=ToolProvider.getSystemJavaCompiler();
        if(compiler==null)throw new IOException("Run using the JDK, not a JRE");
        List<File> files=new ArrayList<>();for(String p:sources.keySet())files.add(root.resolve(p).toFile());
        try(StandardJavaFileManager manager=compiler.getStandardFileManager(null,Locale.US,StandardCharsets.UTF_8)) {
            JavacTask task=(JavacTask)compiler.getTask(null,manager,null,List.of("-proc:none"),null,manager.getJavaFileObjectsFromFiles(files));
            List<ClassDef> found=new ArrayList<>();
            for(CompilationUnitTree unit:task.parse()) {
                String file=Path.of(unit.getSourceFile().toUri()).getFileName().toString();
                for(Tree declaration:unit.getTypeDecls())if(declaration instanceof ClassTree ct && ct.getKind()==Tree.Kind.CLASS) {
                    ClassDef c=new ClassDef(ct.getSimpleName().toString(),file);
                    c.tree=ct;
                    for(Tree member:ct.getMembers()) {
                        if(member instanceof VariableTree v) {
                            Set<javax.lang.model.element.Modifier> flags=v.getModifiers().getFlags();
                            c.fields.add(new FieldDef(v.getName().toString(),normalizeType(v.getType().toString()),
                                flags.contains(javax.lang.model.element.Modifier.PRIVATE),flags.contains(javax.lang.model.element.Modifier.STATIC)));
                        } else if(member instanceof MethodTree m) {
                            if(m.getReturnType()==null)c.ctors.add(m);else c.methods.add(m);
                        }
                    }
                    found.add(c);
                }
            }
            return found;
        }
    }
    static String normalizeType(String type){return type.replaceAll("\\s+","").replaceAll("^.*\\.","");}
    static boolean hasReference(ClassDef base,ClassDef other){
        return base.fields.stream().anyMatch(f->f.isPrivate&&!f.isStatic&&f.type.equals(other.name));
    }
    static boolean hasTypedParameter(MethodTree method,String type){
        return method.getParameters().stream().anyMatch(p->normalizeType(p.getType().toString()).equals(type));
    }
    static boolean matchFieldTypes(MethodTree ctor,List<FieldDef> fields){
        if(ctor.getParameters().size()!=fields.size())return false;
        List<String> unmatched=new ArrayList<>();for(FieldDef f:fields)unmatched.add(f.type);
        for(VariableTree p:ctor.getParameters())if(!unmatched.remove(normalizeType(p.getType().toString())))return false;
        return unmatched.isEmpty();
    }
    static boolean parametersMatchSubset(MethodTree ctor,List<FieldDef> fields){
        List<String> unmatched=new ArrayList<>();for(FieldDef f:fields)unmatched.add(f.type);
        for(VariableTree p:ctor.getParameters())if(!unmatched.remove(normalizeType(p.getType().toString())))return false;
        return true;
    }
    static boolean assignsReference(MethodTree ctor,String type,List<String> referenceFields){
        if(ctor.getBody()==null)return false;
        Set<String> paramNames=new HashSet<>();
        for(VariableTree p:ctor.getParameters())if(normalizeType(p.getType().toString()).equals(type))paramNames.add(p.getName().toString());
        if(paramNames.isEmpty())return false;
        final boolean[] found={false};
        new TreeScanner<Void,Void>() {
            @Override public Void visitAssignment(AssignmentTree node,Void unused){
                String lhs=node.getVariable().toString().replaceAll("\\s+","");
                String rhs=node.getExpression().toString().trim();
                for(String field:referenceFields)if((lhs.equals(field)||lhs.equals("this."+field)) && paramNames.contains(rhs))found[0]=true;
                return super.visitAssignment(node,unused);
            }
        }.scan(ctor.getBody(),null);
        return found[0];
    }
    static void removeTree(Path dir) throws IOException {
        if(!Files.exists(dir))return;
        try(var paths=Files.walk(dir)) {
            for(Path p:paths.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);
        }
    }
    static boolean hasUsefulToString(ClassDef c) {
        for(MethodTree m:c.methods) {
            if(!m.getName().contentEquals("toString") || !m.getParameters().isEmpty()
                || !"String".equals(normalizeType(m.getReturnType().toString())) || m.getBody()==null)continue;
            final boolean[] returns={false};
            new TreeScanner<Void,Void>() {
                @Override public Void visitReturn(ReturnTree node,Void ignored) {
                    if(node.getExpression()!=null)returns[0]=true;
                    return super.visitReturn(node,ignored);
                }
            }.scan(m.getBody(),null);
            if(returns[0])return true;
        }
        return false;
    }
    static class TesterEvidence {
        boolean createsBase,createsSecond,noarg,allarg,partial,printsObject;
    }
    static TesterEvidence checkTester(ClassDef tester,ClassDef base,ClassDef second) {
        TesterEvidence out=new TesterEvidence();
        Set<String> objectVariables=new HashSet<>();
        // Collect variables whose *declared types* are the two student classes.
        new TreeScanner<Void,Void>() {
            @Override public Void visitVariable(VariableTree variable,Void ignored) {
                if(variable.getType()!=null) {
                    String type=normalizeType(variable.getType().toString());
                    if(type.equals(base.name)||type.equals(second.name))objectVariables.add(variable.getName().toString());
                }
                return super.visitVariable(variable,ignored);
            }
        }.scan(tester.tree,null);
        int allCount=(int)base.fields.stream().filter(f->!f.isStatic).count();
        List<FieldDef> fields=base.fields.stream().filter(f->!f.isStatic).toList();
        new TreeScanner<Void,Void>() {
            @Override public Void visitNewClass(NewClassTree node,Void ignored) {
                String type=normalizeType(node.getIdentifier().toString());
                int n=node.getArguments().size();
                if(type.equals(base.name)) {
                    out.createsBase=true;
                    if(n==0)out.noarg=true;
                    if(n==allCount && base.ctors.stream().anyMatch(c->c.getParameters().size()==n && matchFieldTypes(c,fields)))out.allarg=true;
                    if(n>0 && n<allCount && base.ctors.stream().anyMatch(c->c.getParameters().size()==n
                        && parametersMatchSubset(c,fields) && hasTypedParameter(c,second.name)))out.partial=true;
                }
                if(type.equals(second.name))out.createsSecond=true;
                return super.visitNewClass(node,ignored);
            }
            @Override public Void visitMethodInvocation(MethodInvocationTree node,Void ignored) {
                String method=node.getMethodSelect().toString();
                if((method.equals("System.out.println")||method.equals("System.out.print")) && node.getArguments().size()==1) {
                    String arg=node.getArguments().get(0).toString().trim();
                    if(objectVariables.contains(arg) || arg.matches("new\\s+(?:"+Pattern.quote(base.name)+"|"+Pattern.quote(second.name)+")\\s*\\(.*"))
                        out.printsObject=true;
                }
                return super.visitMethodInvocation(node,ignored);
            }
        }.scan(tester.tree,null);
        return out;
    }
    static String compileAll(Path src,Set<String> paths,Path target) throws IOException {
        JavaCompiler compiler=ToolProvider.getSystemJavaCompiler();
        if(compiler==null)return "JDK required";
        Files.createDirectories(target);
        List<File> list=new ArrayList<>();for(String p:paths)list.add(src.resolve(p).toFile());
        DiagnosticCollector<JavaFileObject> diags=new DiagnosticCollector<>();
        try(StandardJavaFileManager manager=compiler.getStandardFileManager(diags,Locale.US,StandardCharsets.UTF_8)) {
            boolean ok=Boolean.TRUE.equals(compiler.getTask(null,manager,diags,
                List.of("-proc:none","-encoding","UTF-8","-d",target.toString()),null,
                manager.getJavaFileObjectsFromFiles(list)).call());
            if(ok)return "OK";
            return diags.getDiagnostics().stream().limit(3).map(d->"line "+d.getLineNumber()+": "+d.getMessage(Locale.US).replace('\n',' '))
                .reduce((a,b)->a+" | "+b).orElse("unknown compilation error");
        }
    }
    static String esc(String s){return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;").replace("'","&#39;");}
    static String csv(String s){return "\""+s.replace("\"","\"\"")+"\"";}
    static void reports(List<Student> students) throws IOException {
        StringBuilder csv=new StringBuilder("Name,Username,BaseClass,SecondClass,");
        StringBuilder tsv=new StringBuilder("Name\tUsername\tBaseClass\tSecondClass\t");
        for(String label:LABELS){csv.append(csv(label)).append(',');tsv.append(label).append('\t');}
        csv.append("Total,Notes\n");tsv.append("Total\tNotes\n");
        StringBuilder html=new StringBuilder("""
            <!doctype html><html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
            <title>CustomClass Part 3 Results</title><style>
            :root{font-family:system-ui,Arial,sans-serif;color:#182b3d;background:#f5f7fb}body{max-width:1250px;margin:24px auto;padding:0 18px}
            h1{margin-bottom:5px}.sub{color:#5a697a;margin-bottom:22px}.grid{display:grid;grid-template-columns:repeat(auto-fill,minmax(190px,1fr));gap:11px}
            details{background:white;border:1px solid #dce3ed;border-radius:12px;overflow:hidden;box-shadow:0 2px 5px #0001}
            summary{cursor:pointer;list-style:none;padding:14px}summary::-webkit-details-marker{display:none}summary:hover{background:#f2f7fc}
            .who{font-weight:700;overflow-wrap:anywhere}.cls{font-size:12px;color:#55677a;margin-top:5px;overflow-wrap:anywhere}.cls strong{color:#24384c}
            .score{font-size:30px;font-weight:750;margin-top:7px}.score small{font-size:13px;color:#617285;font-weight:400}
            .detail{padding:8px 14px 16px;border-top:1px solid #e4eaf1;font-size:12px;overflow-wrap:anywhere}
            .line{display:flex;justify-content:space-between;gap:8px;border-bottom:1px solid #edf0f4;padding:7px 0}
            .yes{color:#18783e;font-weight:750}.no{color:#ad3030;font-weight:750}.foot{color:#647485;font-size:12px;margin-top:22px}
            </style></head><body><h1>CustomClass — Extended Project</h1><div class="sub">15-point automated class design assessment · Sorted by GitHub username · Select a card for details</div><div class="grid">
            """);
        for(Student s:students){
            csv.append(csv(s.name)).append(',').append(csv(s.user)).append(',').append(csv(s.base)).append(',').append(csv(s.second)).append(',');
            tsv.append(s.name).append('\t').append(s.user).append('\t').append(s.base).append('\t').append(s.second).append('\t');
            for(int n:s.score){csv.append(n).append(',');tsv.append(n).append('\t');}
            csv.append(s.total()).append(',').append(csv(s.notes)).append('\n');
            tsv.append(s.total()).append('\t').append(s.notes.replace('\t',' ')).append('\n');
            html.append("<details><summary><div class='who'>").append(esc(s.user)).append("</div><div class='cls'>Base: <strong>")
                .append(esc(s.base.isBlank()?"Not found":s.base)).append("</strong></div><div class='cls'>Second: <strong>")
                .append(esc(s.second.isBlank()?"Not found":s.second)).append("</strong></div><div class='score'>")
                .append(s.total()).append("<small> / ").append(LABELS.length).append("</small></div></summary><div class='detail'><p><strong>")
                .append(esc(s.name)).append("</strong></p>");
            for(int i=0;i<LABELS.length;i++)html.append("<div class='line'><span>").append(esc(LABELS[i])).append("</span><span class='")
                .append(s.score[i]==1?"yes":"no").append("'>").append(s.score[i]==1?"✓":"✗").append("</span></div>");
            for(String note:s.detail)html.append("<p>").append(esc(note)).append("</p>");
            html.append("<p>").append(esc(s.notes)).append("</p></div></details>");
        }
        html.append("</div><p class='foot'>Created ").append(esc(ZonedDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm z"))))
            .append(". Local HTML; no server required.</p></body></html>");
        Files.writeString(Path.of("results.csv"),csv.toString(),StandardCharsets.UTF_8);
        Files.writeString(Path.of("results.tsv"),tsv.toString(),StandardCharsets.UTF_8);
        Files.writeString(Path.of("index.html"),html.toString(),StandardCharsets.UTF_8);
    }
}
