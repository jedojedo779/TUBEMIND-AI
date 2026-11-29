import { useEffect, useRef, useState } from 'react'
import {
  Activity, ArrowLeft, AudioLines, BarChart3, Download,
  Bell, BookOpen, Check, ChevronDown, CircleHelp, Clapperboard, Clock3,
  Command, Compass, Copy, FileText, Film, FolderKanban, Gauge, Globe2, Image,
  LayoutDashboard, Lightbulb, Menu, Mic2, MoreHorizontal,
  Play, Plus, Search, Settings2, ShieldCheck, Sparkles, Subtitles,
  WandSparkles, Upload, X, Youtube, Zap,
} from 'lucide-react'

type Page = 'overview' | 'projects' | 'studio' | 'team' | 'analytics' | 'settings' | 'editor'
type ProjectFilter = 'all' | 'active' | 'review' | 'done'
type ProjectItem = { id: string; title: string; type: string; status: string; progress: number; color: string; date: string; icon: string; script?: string; description?: string }
const PROJECTS_STORAGE_KEY = 'tubemind-ai.projects.v1'
function isProjectItem(value: unknown): value is ProjectItem {
  if (!value || typeof value !== 'object') return false
  const item = value as Record<string, unknown>
  return typeof item.id === 'string' && typeof item.title === 'string'
    && typeof item.type === 'string' && typeof item.status === 'string'
    && typeof item.progress === 'number' && Number.isFinite(item.progress)
    && item.progress >= 0 && item.progress <= 100
    && typeof item.color === 'string' && typeof item.date === 'string'
    && typeof item.icon === 'string'
    && (item.script === undefined || typeof item.script === 'string')
    && (item.description === undefined || typeof item.description === 'string')
}
function loadProjects(): ProjectItem[] {
  try {
    const raw = localStorage.getItem(PROJECTS_STORAGE_KEY)
    if (!raw) return projects
    const parsed: unknown = JSON.parse(raw)
    if (!Array.isArray(parsed)) return projects
    return parsed.filter(isProjectItem)
  } catch {
    return projects
  }
}
const navItems: { id: Page; label: string; icon: typeof LayoutDashboard }[] = [
  { id: 'overview', label: 'الرئيسية', icon: LayoutDashboard },
  { id: 'projects', label: 'مشاريعي', icon: FolderKanban },
  { id: 'studio', label: 'استوديو الإنتاج', icon: Clapperboard },
  { id: 'team', label: 'فريق الذكاء الاصطناعي', icon: Sparkles },
  { id: 'analytics', label: 'التحليلات', icon: BarChart3 },
]
const projects: ProjectItem[] = [
  { id: 'sample-ocean', title: 'أسرار المحيطات العميقة', type: 'فيديو طويل', status: 'قيد كتابة السيناريو', progress: 32, color: 'blue', date: 'منذ ساعتين', icon: '🌊' },
  { id: 'sample-inventions', title: '5 اختراعات غيّرت العالم', type: 'YouTube Shorts', status: 'جاهز للمراجعة', progress: 86, color: 'purple', date: 'أمس', icon: '💡' },
  { id: 'sample-ai', title: 'كيف يعمل الذكاء الاصطناعي؟', type: 'فيديو طويل', status: 'اكتمل الإنتاج', progress: 100, color: 'green', date: 'منذ 3 أيام', icon: '🤖' },
]
const agents = [
  { icon: Compass, name: 'باحث الأفكار', desc: 'يكتشف المواضيع الرائجة وفرص المحتوى', tone: 'violet' },
  { icon: FileText, name: 'كاتب السيناريو', desc: 'يكتب نصوصًا جذابة مبنية على البحث', tone: 'blue' },
  { icon: Image, name: 'المخرج الفني', desc: 'يخطط المشاهد والصور المصغرة', tone: 'pink' },
  { icon: AudioLines, name: 'منتج الصوت', desc: 'يجهز التعليق الصوتي والموسيقى', tone: 'orange' },
  { icon: Film, name: 'المونتير', desc: 'يرتب المشاهد والإيقاع والانتقالات', tone: 'green' },
  { icon: Gauge, name: 'خبير YouTube SEO', desc: 'يحسن العنوان والوصف والكلمات المفتاحية', tone: 'cyan' },
]
function App() {
  const [page, setPage] = useState<Page>('overview')
  const [menuOpen, setMenuOpen] = useState(false)
  const [showCreate, setShowCreate] = useState(false)
  const [projectName, setProjectName] = useState('')
  const [activeProjectId, setActiveProjectId] = useState<string | null>(null)
  const [projectType, setProjectType] = useState('long')
  const [notice, setNotice] = useState('')
  const [search, setSearch] = useState('')
  const [localProjects, setLocalProjects] = useState<ProjectItem[]>(loadProjects)
  const [projectFilter, setProjectFilter] = useState<ProjectFilter>('all')
  useEffect(() => {
    try {
      localStorage.setItem(PROJECTS_STORAGE_KEY, JSON.stringify(localProjects))
    } catch {
      setNotice('تعذر حفظ التغييرات محليًا. صدّر نسخة JSON وحرّر مساحة التخزين في المتصفح.')
    }
  }, [localProjects])
  const visibleProjects = localProjects.filter(project => {
    const matchesSearch = project.title.toLocaleLowerCase().includes(search.toLocaleLowerCase())
    const matchesFilter = projectFilter === 'all'
      || (projectFilter === 'active' && project.progress > 0 && project.progress < 100)
      || (projectFilter === 'review' && project.status.includes('مراجعة'))
      || (projectFilter === 'done' && project.progress === 100)
    return matchesSearch && matchesFilter
  })
  const current = page === 'editor' ? 'محرر المشروع' : navItems.find(item => item.id === page)?.label ?? 'الإعدادات'
  const activeProject = localProjects.find(project => project.id === activeProjectId) ?? null
  function openProject(project: ProjectItem) {
    setActiveProjectId(project.id)
    setPage('editor')
  }
  function deleteActiveProject() {
    if (!activeProjectId) return
    if (!window.confirm('هل تريد حذف هذا المشروع من مساحة العمل على هذا الجهاز؟')) return
    setLocalProjects(current => current.filter(project => project.id !== activeProjectId))
    setActiveProjectId(null)
    setPage('projects')
    setNotice('تم حذف المشروع من مساحة العمل المحلية.')
  }
  function updateActiveProject(patch: Partial<ProjectItem>) {
    if (!activeProjectId) return
    setLocalProjects(current => current.map(project => project.id === activeProjectId ? { ...project, ...patch, date: 'الآن' } : project))
  }

  function importProjects(incoming: ProjectItem[]) {
    setLocalProjects(current => {
      const existingIds = new Set(current.map(project => project.id))
      const fresh = incoming.filter(project => !existingIds.has(project.id))
      return [...fresh, ...current]
    })
    setNotice('تم استيراد المشاريع الجديدة. تم تجاهل أي معرّفات موجودة بالفعل.')
  }

  function createProject() {
    if (!projectName.trim()) return
    setLocalProjects(current => [{ id: `project-${Date.now()}`, title: projectName.trim(), type: projectType === 'short' ? 'YouTube Shorts' : 'فيديو طويل', status: 'مسودة جديدة', progress: 0, color: 'blue', date: 'الآن', icon: '✨', script: '' }, ...current])
    setProjectName('')
    setShowCreate(false)
    setPage('projects')
    setNotice('تم إنشاء المشروع كمسودة محلية. ربط خدمات الذكاء الاصطناعي سيأتي في مرحلة التكامل.')
  }

  return <div className="app-shell">
    <aside className={`sidebar ${menuOpen ? 'sidebar-open' : ''}`}>
      <div className="brand"><div className="brand-mark"><Play size={19} fill="currentColor" /></div><div><b>TUBEMIND<span> AI</span></b><small>YOUR CONTENT STUDIO</small></div><button className="mobile-close icon-button" onClick={() => setMenuOpen(false)} aria-label="إغلاق القائمة"><X /></button></div>
      <div className="workspace-switch"><div className="workspace-avatar">W</div><div><b>مساحة العمل الرئيسية</b><small>الخطة المجانية التجريبية</small></div><ChevronDown size={15} /></div>
      <div className="nav-caption">مساحة العمل</div>
      <nav>{navItems.map(item => <button key={item.id} className={`nav-item ${page === item.id ? 'active' : ''}`} onClick={() => { setPage(item.id); setMenuOpen(false) }}><item.icon size={18} /><span>{item.label}</span>{item.id === 'studio' && <span className="nav-new">جديد</span>}</button>)}</nav>
      <div className="nav-caption tools-caption">أدوات الإنتاج</div>
      <button className="nav-item" onClick={() => { setPage('studio'); setMenuOpen(false) }}><Lightbulb size={18} /><span>مولّد الأفكار</span></button>
      <button className="nav-item" onClick={() => { setPage('studio'); setMenuOpen(false) }}><Mic2 size={18} /><span>استوديو الصوت</span></button>
      <button className="nav-item" onClick={() => { setPage('studio'); setMenuOpen(false) }}><Subtitles size={18} /><span>الترجمة والتفريغ</span></button>
      <div className="sidebar-spacer" />
      <div className="help-card"><div className="help-icon"><CircleHelp size={18} /></div><b>محتاج مساعدة؟</b><p>اكتشف كيف يعمل فريقك الذكي خطوة بخطوة.</p><button onClick={() => setNotice('دليل الاستخدام سيتم إضافته قريبًا.')}>استكشف الدليل <ArrowLeft size={14} /></button></div>
      <button className="nav-item settings-link" onClick={() => setPage('settings')}><Settings2 size={18} /><span>الإعدادات</span></button>
      <div className="profile-row"><div className="profile-avatar">W</div><div><b>صانع المحتوى</b><small>مساحة شخصية</small></div><MoreHorizontal size={19} /></div>
    </aside>
    {menuOpen && <button className="mobile-scrim" onClick={() => setMenuOpen(false)} aria-label="إغلاق القائمة" />}
    <main className="main-area">
      <header className="topbar"><div className="topbar-right"><button className="mobile-menu icon-button" onClick={() => setMenuOpen(true)} aria-label="فتح القائمة"><Menu /></button><div className="breadcrumb">مساحة العمل <span>/</span> <b>{current}</b></div></div><div className="topbar-actions"><label className="search-box"><Search size={16} /><input value={search} onChange={e => setSearch(e.target.value)} placeholder="ابحث في مشاريعك..." /></label><button className="icon-button notification" aria-label="الإشعارات"><Bell size={18} /><i /></button><div className="top-avatar">W</div></div></header>
      <div className="page-content">
        {notice && <div className="notice"><Check size={17} /><span>{notice}</span><button onClick={() => setNotice('')} aria-label="إغلاق"><X size={16} /></button></div>}
        {page === 'overview' && <Overview onCreate={() => setShowCreate(true)} onNavigate={setPage} items={localProjects} />}
        {page === 'projects' && <Projects items={visibleProjects} allItems={localProjects} filter={projectFilter} onFilterChange={setProjectFilter} onCreate={() => setShowCreate(true)} onOpen={openProject} onImport={importProjects} />}
        {page === 'studio' && <Studio onCreate={() => setShowCreate(true)} />}
        {page === 'team' && <Team />}
        {page === 'analytics' && <Analytics />}
        {page === 'settings' && <Settings />}
        {page === 'editor' && activeProject && <ProjectEditor project={activeProject} onChange={updateActiveProject} onBack={() => setPage('projects')} onDelete={deleteActiveProject} />}
      </div>
      <footer className="footer"><span>© 2026 TUBEMIND AI</span><span><i className="status-dot" /> كل الأنظمة الأساسية جاهزة للتهيئة</span><a href="https://www.youtube.com/" target="_blank" rel="noreferrer"><Youtube size={14} /> YouTube</a></footer>
    </main>
    {showCreate && <div className="modal-backdrop" onMouseDown={e => { if (e.target === e.currentTarget) setShowCreate(false) }}><section className="create-modal" role="dialog" aria-modal="true" aria-labelledby="create-title"><div className="modal-head"><div><span className="eyebrow">ابدأ فكرة جديدة</span><h2 id="create-title">أنشئ مشروع محتوى</h2></div><button className="icon-button" onClick={() => setShowCreate(false)} aria-label="إغلاق"><X /></button></div><label className="field-label">اسم المشروع</label><input className="text-field" autoFocus value={projectName} onChange={e => setProjectName(e.target.value)} placeholder="مثال: أسرار الفضاء التي لا تعرفها..." /><label className="field-label">نوع المحتوى</label><div className="type-options"><button className={projectType === 'long' ? 'selected' : ''} onClick={() => setProjectType('long')}><Film /><b>فيديو طويل</b><small>محتوى تفصيلي لليوتيوب</small></button><button className={projectType === 'short' ? 'selected' : ''} onClick={() => setProjectType('short')}><Zap /><b>Shorts</b><small>فيديو قصير وسريع</small></button></div><button className="primary-button full-button" disabled={!projectName.trim()} onClick={createProject}><Plus size={17} /> إنشاء المشروع <ArrowLeft size={16} /></button><p className="modal-note">سيتم حفظ المشروع كمسودة. لن يتم نشر أي محتوى دون موافقتك.</p></section></div>}
  </div>
}

function PageHeading({ eyebrow, title, description, action }: { eyebrow: string; title: string; description: string; action?: React.ReactNode }) {
  return <div className="page-heading"><div><div className="eyebrow">{eyebrow}</div><h1>{title}</h1><p>{description}</p></div>{action}</div>
}
function Overview({ onCreate, onNavigate, items }: { onCreate: () => void; onNavigate: (page: Page) => void; items: typeof projects }) {
  return <>
    <PageHeading eyebrow="الأحد، 29 نوفمبر 2026" title="أهلاً بك في استوديو المحتوى 👋" description="حوّل أفكارك إلى فيديوهات احترافية، ودع فريق الذكاء الاصطناعي يساعدك في كل خطوة." action={<button className="primary-button" onClick={onCreate}><Plus size={17} /> مشروع جديد</button>} />
    <section className="hero-banner"><div className="hero-copy"><div className="hero-pill"><Sparkles size={13} /> استوديو صناعة المحتوى الذكي</div><h2>فكرتك تستحق أن<br /><span>يراها العالم.</span></h2><p>من أول فكرة إلى فيديو جاهز للنشر — فريق متكامل من وكلاء الذكاء الاصطناعي يعمل معك.</p><button className="hero-button" onClick={onCreate}>ابدأ مشروعك الأول <ArrowLeft size={16} /></button></div><div className="hero-art"><div className="orbit orbit-one" /><div className="orbit orbit-two" /><div className="hero-core"><Play size={34} fill="currentColor" /></div><div className="orbit-chip chip-one"><Lightbulb /></div><div className="orbit-chip chip-two"><AudioLines /></div><div className="orbit-chip chip-three"><Film /></div><div className="orbit-chip chip-four"><Image /></div><div className="hero-spark spark-one">✦</div><div className="hero-spark spark-two">✧</div></div><div className="hero-glow" /></section>
    <div className="section-title"><div><h2>نظرة عامة</h2><p>ملخص نشاط مساحة العمل</p></div><span className="live-label"><i /> مساحة العمل</span></div>
    <div className="stats-grid"><Stat icon={FolderKanban} label="إجمالي المشاريع" value={String(items.length).padStart(2,'0')} delta="مشاريعك الحالية" tone="blue" /><Stat icon={Clapperboard} label="قيد الإنتاج" value={String(items.filter(p => p.progress > 0 && p.progress < 100).length).padStart(2,'0')} delta="مشاريع نشطة" tone="violet" /><Stat icon={Check} label="جاهز للمراجعة" value={String(items.filter(p => p.status.includes('مراجعة')).length).padStart(2,'0')} delta="بانتظار قرارك" tone="green" /><Stat icon={Clock3} label="وقت تم توفيره" value="—" delta="سيظهر بعد تفعيل التكامل" tone="orange" /></div>
    <div className="content-grid"><section className="panel projects-panel"><div className="panel-heading"><div><h3>المشاريع الأخيرة</h3><p>تابع تقدم أعمالك الإبداعية</p></div><button className="text-button" onClick={() => onNavigate('projects')}>عرض الكل <ArrowLeft size={14} /></button></div><div className="project-list">{items.slice(0,3).map((p,i)=><ProjectRow key={p.title+i} project={p} />)}</div></section><section className="panel pipeline-panel"><div className="panel-heading"><div><h3>خط إنتاج الفيديو</h3><p>رحلة الفكرة حتى النشر</p></div><span className="pipeline-count">6 مراحل</span></div><div className="pipeline">{[{icon:Lightbulb,label:'الفكرة والبحث'},{icon:FileText,label:'كتابة السيناريو'},{icon:Image,label:'المشاهد والصور'},{icon:Mic2,label:'التعليق الصوتي'},{icon:Film,label:'المونتاج'},{icon:Youtube,label:'المراجعة والنشر'}].map((s,i)=><div className="pipeline-step" key={s.label}><div className={`pipeline-icon step-${i}`}><s.icon size={16}/></div><span>{s.label}</span>{i===0?<Check size={14} className="step-check"/>:<span className="step-lock">·</span>}</div>)}</div><div className="pipeline-foot"><ShieldCheck size={15}/> النشر لا يتم إلا بعد موافقتك</div></section></div>
    <div className="bottom-promo"><div className="promo-icon"><Command /></div><div><b>كل أدواتك الإبداعية في مكان واحد</b><p>اكتشف فريق الذكاء الاصطناعي وتعرّف على مهام كل وكيل.</p></div><button className="secondary-button" onClick={() => onNavigate('team')}>اكتشف الفريق <ArrowLeft size={15}/></button></div>
  </>
}
function Stat({ icon: Icon, label, value, delta, tone }: { icon: typeof Activity; label: string; value: string; delta: string; tone: string }) { return <div className="stat-card"><div className={`stat-icon ${tone}`}><Icon size={18}/></div><span className="stat-label">{label}</span><strong>{value}</strong><small>{delta}</small></div> }
function ProjectRow({ project }: { project: ProjectItem }) { return <div className="project-row"><div className={`project-thumb ${project.color}`}>{project.icon}</div><div className="project-info"><b>{project.title}</b><span>{project.type} <i>•</i> {project.date}</span><div className="progress-track"><div style={{width:`${project.progress}%`}} /></div></div><div className="project-status"><span className={`status-tag ${project.progress===100?'done':project.progress===0?'draft':'working'}`}>{project.status}</span><small>{project.progress}%</small></div><button className="icon-button row-more" aria-label="خيارات المشروع"><MoreHorizontal size={18}/></button></div> }
function Projects({ items, allItems, filter, onFilterChange, onCreate, onOpen, onImport }: { items: ProjectItem[]; allItems: ProjectItem[]; filter: ProjectFilter; onFilterChange: (filter: ProjectFilter) => void; onCreate: () => void; onOpen: (project: ProjectItem) => void; onImport: (projects: ProjectItem[]) => void }) {
  const fileInput = useRef<HTMLInputElement>(null)
  function exportBackup() {
    const payload = { format: 'tubemind-ai-projects', version: 1, exportedAt: new Date().toISOString(), projects: allItems }
    const blob = new Blob([JSON.stringify(payload, null, 2)], { type: 'application/json' })
    const url = URL.createObjectURL(blob)
    const anchor = document.createElement('a')
    anchor.href = url
    anchor.download = `tubemind-ai-backup-${new Date().toISOString().slice(0, 10)}.json`
    anchor.click()
    URL.revokeObjectURL(url)
  }
  async function importBackup(file?: File) {
    if (!file) return
    try {
      const parsed: unknown = JSON.parse(await file.text())
      const list = Array.isArray(parsed) ? parsed
        : parsed && typeof parsed === 'object' && 'format' in parsed && (parsed as { format?: unknown }).format === 'tubemind-ai-projects'
          && 'projects' in parsed ? (parsed as { projects: unknown }).projects : null
      if (!Array.isArray(list)) throw new Error('invalid')
      const valid = list.filter(isProjectItem)
      if (valid.length === 0) throw new Error('empty')
      onImport(valid)
    } catch {
      window.alert('ملف النسخة الاحتياطية غير صالح أو لا يحتوي على مشاريع متوافقة.')
    } finally {
      if (fileInput.current) fileInput.current.value = ''
    }
  }
  return <>
    <PageHeading eyebrow="مكتبة أعمالك" title="مشاريع المحتوى" description="كل أفكارك وفيديوهاتك في مكان واحد، من المسودة إلى النشر." action={<button className="primary-button" onClick={onCreate}><Plus size={17}/> مشروع جديد</button>}/>
    <div className="project-tools">
      <div className="backup-copy"><b>نسخة احتياطية محلية</b><span>صدّر مشاريعك أو استورد نسخة سابقة على هذا الجهاز.</span></div>
      <div className="backup-actions">
        <button className="secondary-button" onClick={exportBackup} disabled={allItems.length === 0}><Download size={15}/> تصدير JSON</button>
        <button className="secondary-button" onClick={() => fileInput.current?.click()}><Upload size={15}/> استيراد نسخة</button>
        <input ref={fileInput} type="file" accept="application/json,.json" hidden onChange={event => void importBackup(event.target.files?.[0])}/>
      </div>
    </div>
    <div className="filter-row"><button className={`filter-chip ${filter === 'all' ? 'selected' : ''}`} onClick={() => onFilterChange('all')}>الكل</button><button className={`filter-chip ${filter === 'active' ? 'selected' : ''}`} onClick={() => onFilterChange('active')}>قيد الإنتاج</button><button className={`filter-chip ${filter === 'review' ? 'selected' : ''}`} onClick={() => onFilterChange('review')}>جاهز للمراجعة</button><button className={`filter-chip ${filter === 'done' ? 'selected' : ''}`} onClick={() => onFilterChange('done')}>مكتمل</button></div>
    <div className="project-cards">{items.map((p,i)=><article className="project-card" key={p.id || p.title+i}><div className={`project-card-art ${p.color}`}><span>{p.icon}</span><small>{p.type}</small></div><div className="project-card-body"><span className={`status-tag ${p.progress === 100 ? 'done' : p.progress === 0 ? 'draft' : 'working'}`}>{p.status}</span><h3>{p.title}</h3><p>آخر تحديث: {p.date}</p><div className="progress-track"><div style={{width:`${p.progress}%`}}/></div><div className="card-progress"><span>تقدم الإنتاج</span><b>{p.progress}%</b></div><button className="open-project-button" onClick={() => onOpen(p)}>فتح مساحة المشروع <ArrowLeft size={14}/></button></div></article>)}</div>
    {items.length===0&&<div className="empty-state"><FolderKanban/><h3>لا توجد مشاريع مطابقة</h3><p>جرّب كلمة بحث أخرى أو أنشئ مشروعًا جديدًا.</p></div>}
  </>
}

function ProjectEditor({ project, onChange, onBack, onDelete }: { project: ProjectItem; onChange: (patch: Partial<ProjectItem>) => void; onBack: () => void; onDelete: () => void }) {
  const words = project.script?.trim() ? project.script.trim().split(/\\s+/).length : 0
  function downloadScript() {
    const blob = new Blob([project.script ?? ''], { type: 'text/plain;charset=utf-8' })
    const url = URL.createObjectURL(blob)
    const anchor = document.createElement('a')
    anchor.href = url
    anchor.download = `${(project.title || 'tubemind-script').replace(/[^\\p{L}\\p{N}-]+/gu, '-').slice(0, 60)}.txt`
    anchor.click()
    URL.revokeObjectURL(url)
  }
  async function copyScript() {
    try {
      await navigator.clipboard.writeText(project.script ?? '')
      window.alert('تم نسخ السيناريو.')
    } catch {
      window.alert('تعذر النسخ من المتصفح. استخدم زر تنزيل السيناريو بدلًا من ذلك.')
    }
  }
  return <>
    <PageHeading eyebrow="مساحة العمل الإبداعية" title={project.title} description={`محرر المشروع · ${project.type} · يتم حفظ التعديلات تلقائيًا على هذا الجهاز.`} action={<div className="editor-actions"><button className="secondary-button" onClick={copyScript} disabled={!project.script?.trim()}><Copy size={14}/> نسخ السيناريو</button><button className="secondary-button" onClick={downloadScript} disabled={!project.script?.trim()}><Download size={14}/> تنزيل TXT</button><button className="danger-button" onClick={onDelete}>حذف المشروع</button><button className="secondary-button" onClick={onBack}><ArrowLeft size={15}/> العودة للمشاريع</button></div>} />
    <div className="editor-layout">
      <section className="panel editor-main">
        <div className="panel-heading"><div><h3>سيناريو الفيديو</h3><p>اكتب وعدّل النص الأساسي قبل الانتقال للإنتاج.</p></div><button className="text-button" onClick={() => onChange({ script: project.script?.trim() ? project.script : 'المقدمة\\n[افتتاحية تشد الانتباه]\\n\\nالمشهد الأول\\n[الفكرة والمعلومة الرئيسية]\\n\\nالمشهد الثاني\\n[التفاصيل والأمثلة]\\n\\nالخاتمة\\n[ملخص ودعوة للتفاعل]' })}>إضافة هيكل سيناريو</button></div>
        <textarea className="script-editor" value={project.script ?? ''} onChange={event => onChange({ script: event.target.value })} placeholder="ابدأ بكتابة المقدمة، ثم قسّم السيناريو إلى مشاهد وفقرات..." />
        <div className="editor-footer"><span>{words} كلمة</span><span><Check size={14}/> يتم الحفظ تلقائيًا</span></div>
      </section>
      <aside className="panel editor-side">
        <h3>بيانات المشروع</h3>
        <label className="field-label">عنوان المشروع</label>
        <input className="text-field" value={project.title} onChange={event => onChange({ title: event.target.value })}/>
        <label className="field-label">وصف الفكرة</label>
        <textarea className="description-editor" value={project.description ?? ''} onChange={event => onChange({ description: event.target.value })} placeholder="ما الفكرة الأساسية؟ ومن الجمهور المستهدف؟" />
        <label className="field-label">مرحلة الإنتاج</label>
        <select className="text-field" value={project.status} onChange={event => onChange({ status: event.target.value })}>
          <option>مسودة جديدة</option><option>قيد البحث</option><option>قيد كتابة السيناريو</option><option>قيد الإنتاج</option><option>جاهز للمراجعة</option><option>اكتمل الإنتاج</option>
        </select>
        <div className="editor-progress"><div><span>تقدم العمل</span><b>{project.progress}%</b></div><input type="range" min="0" max="100" step="5" value={project.progress} onChange={event => onChange({ progress: Number(event.target.value) })}/></div>
        <div className="notice info-notice"><ShieldCheck size={16}/><span>لا يوجد نشر تلقائي. قرار النشر سيظل يدويًا.</span></div>
      </aside>
    </div>
  </>
}

function Studio({ onCreate }: { onCreate: () => void }) { return <><PageHeading eyebrow="مساحة الإبداع" title="استوديو الإنتاج" description="ابدأ من فكرة، ثم وجّه فريقك الذكي لإعداد عناصر الفيديو خطوة بخطوة."/><div className="studio-intro"><div className="studio-intro-icon"><WandSparkles size={27}/></div><div><h2>ما الذي تريد صنعه اليوم؟</h2><p>اختر نقطة البداية وسنجهز لك مساحة العمل المناسبة.</p></div></div><div className="studio-grid">{[{icon:Lightbulb,title:'اكتشاف فكرة',desc:'ابحث عن موضوعات وفرص محتوى تناسب قناتك.',tag:'بحث واتجاهات'},{icon:FileText,title:'كتابة سيناريو',desc:'حوّل فكرتك إلى نص منظم ومشوق للمشاهد.',tag:'كتابة إبداعية'},{icon:Image,title:'تخطيط المشاهد',desc:'أنشئ تصورًا بصريًا لكل لقطة في الفيديو.',tag:'إخراج فني'},{icon:Mic2,title:'إعداد التعليق الصوتي',desc:'جهز النص للتسجيل أو مزودات تحويل النص لصوت.',tag:'صوت'},{icon:Film,title:'تجهيز المونتاج',desc:'رتب المشاهد واللقطات والترجمة في خطة تحرير.',tag:'ما بعد الإنتاج'},{icon:Youtube,title:'تحسين YouTube',desc:'جهز العنوان والوصف والكلمات المفتاحية والصورة.',tag:'SEO'}].map((x,i)=><button className="studio-tool" key={x.title} onClick={onCreate}><div className={`tool-icon tool-${i}`}><x.icon size={21}/></div><span className="tool-tag">{x.tag}</span><h3>{x.title}</h3><p>{x.desc}</p><span className="tool-link">ابدأ الآن <ArrowLeft size={14}/></span></button>)}</div><div className="notice info-notice"><ShieldCheck size={17}/><span>هذه واجهة تأسيسية: أدوات التوليد الفعلية ستُفعّل بعد توصيل مزودات الذكاء الاصطناعي والصوت والفيديو.</span></div></> }
function Team() { return <><PageHeading eyebrow="فريقك الإبداعي" title="فريق الذكاء الاصطناعي" description="وكلاء متخصصون يتعاونون في مراحل إنتاج المحتوى. كل دور واضح ويمكن مراجعته."/><div className="agent-summary"><div className="agent-orb"><Sparkles/></div><div><b>مدير الإنتاج الذكي</b><p>ينسق المهام ويوزع العمل على الوكلاء بالترتيب المناسب.</p></div><span className="status-tag draft">بانتظار التهيئة</span></div><div className="agent-grid">{agents.map((a,i)=><article className="agent-card" key={a.name}><div className={`agent-icon ${a.tone}`}><a.icon size={21}/></div><span className="agent-number">AGENT 0{i+1}</span><h3>{a.name}</h3><p>{a.desc}</p><div className="agent-card-foot"><span><i/> غير متصل بمزود AI</span><MoreHorizontal size={17}/></div></article>)}</div><div className="notice info-notice"><ShieldCheck size={17}/><span>لن يتم تشغيل وكلاء بخدمات خارجية أو استهلاك أي رصيد مدفوع قبل موافقتك وتحديد المزود.</span></div></> }
function Analytics() { return <><PageHeading eyebrow="أداء قناتك" title="التحليلات" description="لوحة متابعة أداء المحتوى والقنوات المتصلة."/><div className="connect-card"><div className="connect-logo"><Youtube size={28}/></div><div><h2>اربط قناتك على YouTube</h2><p>بعد الربط، ستتمكن من متابعة المشاهدات ووقت المشاهدة ونمو المشتركين.</p></div><button className="secondary-button" onClick={()=>alert('تكامل YouTube OAuth سيتم تنفيذه في مرحلة ربط القنوات.')}>إعداد الربط <ArrowLeft size={15}/></button></div><div className="stats-grid analytics-stats"><Stat icon={Play} label="المشاهدات" value="—" delta="بانتظار ربط القناة" tone="blue"/><Stat icon={Clock3} label="وقت المشاهدة" value="—" delta="بانتظار ربط القناة" tone="violet"/><Stat icon={Activity} label="المشتركون" value="—" delta="بانتظار ربط القناة" tone="green"/><Stat icon={BarChart3} label="متوسط التفاعل" value="—" delta="بانتظار ربط القناة" tone="orange"/></div></> }
function Settings() { return <><PageHeading eyebrow="تفضيلاتك" title="الإعدادات" description="إعداد مساحة العمل واللغة ومزودات الخدمات."/><div className="settings-list"><div><div><Globe2/><section><b>لغة الواجهة</b><small>العربية — من اليمين إلى اليسار</small></section></div><span className="setting-value">العربية <ChevronDown size={15}/></span></div><div><div><ShieldCheck/><section><b>مراجعة النشر</b><small>لا يتم النشر إلا بعد موافقتك الصريحة</small></section></div><span className="setting-enabled"><Check size={14}/> مفعّل دائمًا</span></div><div><div><Zap/><section><b>مزودات الذكاء الاصطناعي</b><small>لا توجد مفاتيح API أو خدمات مدفوعة مفعّلة</small></section></div><span className="status-tag draft">غير مهيّأ</span></div><div><div><BookOpen/><section><b>مركز المساعدة</b><small>دليل إعداد مساحة العمل واستخدامها</small></section></div><ArrowLeft size={17}/></div></div></> }

export default App
