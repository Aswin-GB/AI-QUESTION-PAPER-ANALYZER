import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import {
  Activity, ArrowDownToLine, ArrowLeft, ArrowRight, BookOpen, Check, ChevronDown, CircleHelp,
  Clock3, FileBarChart2, FileCheck2, FilePlus2, FileText, GraduationCap, LayoutDashboard,
  LoaderCircle, LogOut, Menu, MoreHorizontal, Search, Settings2, ShieldCheck, Sparkles,
  Upload, X, Zap,
} from 'lucide-react'
import {
  Bar, BarChart, CartesianGrid, Cell, Pie, PieChart, ResponsiveContainer, Tooltip, XAxis, YAxis,
} from 'recharts'

const API = '/api'
const NAV = [
  { label: 'Dashboard', icon: LayoutDashboard, page: 'Dashboard' },
  { label: 'New analysis', icon: FilePlus2, page: 'New analysis' },
  { label: 'Analysis results', icon: Activity, page: 'Analysis results' },
  { label: 'Question bank', icon: BookOpen, page: 'Question bank' },
  { label: 'Analysis history', icon: Clock3, page: 'Analysis history' },
  { label: 'Reports', icon: FileBarChart2, page: 'Reports' },
]
const DIFFICULTY = { EASY: '#38cda4', MEDIUM: '#f5ae50', HARD: '#f17478' }
const BLOOM = ['REMEMBER', 'UNDERSTAND', 'APPLY', 'ANALYZE', 'EVALUATE', 'CREATE']
const fmt = (date) => date ? new Date(date).toLocaleDateString(undefined, { month: 'short', day: 'numeric', year: 'numeric' }) : '—'
const pretty = (value) => value ? value[0] + value.slice(1).toLowerCase() : '—'

async function request(path, options = {}) {
  let response
  try {
    response = await fetch(`${API}${path}`, options)
  } catch {
    throw new Error('Cannot connect to PaperIQ. Make sure the Spring Boot backend is running.')
  }
  if (!response.ok) {
    let message = `Request failed (HTTP ${response.status}). Please try again.`
    try { message = (await response.json()).message || message } catch { /* use the readable fallback */ }
    throw new Error(message)
  }
  if (response.status === 204) return null
  return response
}

function App() {
  const [page, setPage] = useState('Dashboard')
  const [dashboard, setDashboard] = useState(null)
  const [history, setHistory] = useState([])
  const [bank, setBank] = useState([])
  const [analysis, setAnalysis] = useState(null)
  const [questions, setQuestions] = useState([])
  const [paperName, setPaperName] = useState('')
  const [subject, setSubject] = useState(localStorage.getItem('paperiq.subject') || '')
  const [uploadName, setUploadName] = useState('')
  const [search, setSearch] = useState('')
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')
  const [success, setSuccess] = useState('')
  const [selectedQuestion, setSelectedQuestion] = useState(null)
  const [mobileOpen, setMobileOpen] = useState(false)
  const [reviewBloom, setReviewBloom] = useState('UNDERSTAND')
  const [reviewDifficulty, setReviewDifficulty] = useState('MEDIUM')
  const fileInput = useRef(null)

  const refresh = useCallback(async () => {
    try {
      const [dashboardResponse, historyResponse, bankResponse] = await Promise.all([
        request('/dashboard'), request('/analyses'), request('/questions'),
      ])
      setDashboard(await dashboardResponse.json())
      setHistory(await historyResponse.json())
      setBank(await bankResponse.json())
    } catch (e) { setError(e.message) }
  }, [])
  useEffect(() => { refresh() }, [refresh])
  useEffect(() => { if (success) { const t = setTimeout(() => setSuccess(''), 3500); return () => clearTimeout(t) } }, [success])
  useEffect(() => { if (error) { const t = setTimeout(() => setError(''), 6000); return () => clearTimeout(t) } }, [error])

  const openAnalysis = async (id) => {
    setLoading(true); setError('')
    try {
      const response = await request(`/analyses/${id}`)
      setAnalysis(await response.json()); setPage('Analysis results')
    } catch (e) { setError(e.message) } finally { setLoading(false) }
  }
  const onFile = async (file) => {
    if (!file) return
    setLoading(true); setError(''); setSuccess('')
    const form = new FormData(); form.append('file', file)
    try {
      const response = await request('/extract', { method: 'POST', body: form })
      const extracted = await response.json()
      setPaperName(extracted.paperName); setUploadName(file.name); setQuestions(extracted.questions)
      setPage('New analysis'); setSuccess(`${extracted.questions.length} questions extracted. Review them before analyzing.`)
    } catch (e) { setError(e.message) } finally { setLoading(false) }
  }
  const startAnalysis = async () => {
    setLoading(true); setError('')
    try {
      const response = await request('/analyses', {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ paperName: paperName.trim(), subject: subject.trim() || 'General', questions }),
      })
      const result = await response.json()
      setAnalysis(result); setPage('Analysis results'); await refresh()
      setSuccess('Analysis complete. Your results have been saved.')
    } catch (e) { setError(e.message) } finally { setLoading(false) }
  }
  const submitReview = async () => {
    if (!analysis || !selectedQuestion) return
    setLoading(true); setError('')
    try {
      const response = await request(`/analyses/${analysis.id}/questions/${selectedQuestion.id}`, {
        method: 'PATCH', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ bloomLevel: reviewBloom, difficulty: reviewDifficulty }),
      })
      setAnalysis(await response.json()); setSelectedQuestion(null); await refresh()
      setSuccess('Teacher review saved separately from the original prediction.')
    } catch (e) { setError(e.message) } finally { setLoading(false) }
  }
  const removeAnalysis = async (item) => {
    if (!window.confirm(`Delete "${item.paperName}" and its analysis? This cannot be undone.`)) return
    try {
      await request(`/analyses/${item.id}`, { method: 'DELETE' })
      if (analysis?.id === item.id) setAnalysis(null)
      await refresh(); setSuccess('Analysis deleted.')
    } catch (e) { setError(e.message) }
  }
  const downloadReport = (id, format) => { window.location.href = `${API}/analyses/${id}/report.${format}` }
  const filteredHistory = useMemo(() => history.filter((item) =>
    `${item.paperName} ${item.subject}`.toLowerCase().includes(search.toLowerCase())), [history, search])

  const navigate = (next) => {
    setPage(next); setMobileOpen(false); setError('')
    if (next === 'New analysis') { setQuestions([]); setPaperName(''); setUploadName('') }
  }
  const addQuestion = () => setQuestions((items) => [...items, ''])
  const editQuestion = (index, value) => setQuestions((items) => items.map((item, i) => i === index ? value : item))
  const removeQuestion = (index) => setQuestions((items) => items.filter((_, i) => i !== index))

  return (
    <div className="app-shell">
      <aside className={`sidebar ${mobileOpen ? 'sidebar-open' : ''}`}>
        <div className="brand"><div className="brand-mark"><GraduationCap size={21} /></div><div><strong>paper<span>IQ</span></strong><small>ACADEMIC INTELLIGENCE</small></div></div>
        <div className="workspace-label">WORKSPACE</div>
        <nav className="side-nav">
          {NAV.map(({ label, icon: Icon, page: target }) => (
            <button key={label} className={`nav-item ${page === target ? 'active' : ''}`} onClick={() => navigate(target)}>
              <Icon size={18} strokeWidth={1.8} /><span>{label}</span>{label === 'New analysis' && <span className="nav-plus">+</span>}
            </button>
          ))}
        </nav>
        <div className="sidebar-bottom">
          <div className="tip-card"><div className="tip-icon"><Sparkles size={16} /></div><strong>Make every question count.</strong><p>Understand the cognitive balance of your assessments.</p><button onClick={() => navigate('New analysis')}>Analyze a paper <ArrowRight size={14} /></button></div>
          <button className={`nav-item ${page === 'Settings' ? 'active' : ''}`} onClick={() => navigate('Settings')}><Settings2 size={18} /><span>Settings</span></button>
          <button className="nav-item logout" onClick={() => { setSuccess('This demo does not use signed-in accounts. Your analyses stay in the configured database.'); setPage('Dashboard') }}><LogOut size={18} /><span>Sign out</span></button>
          <div className="profile"><div className="avatar">T</div><div className="profile-copy"><strong>Teaching workspace</strong><small>Educator plan</small></div><MoreHorizontal size={19} /></div>
        </div>
      </aside>
      {mobileOpen && <button className="mobile-backdrop" aria-label="Close menu" onClick={() => setMobileOpen(false)} />}
      <main className="main-area">
        <header className="topbar"><button className="mobile-menu" onClick={() => setMobileOpen(true)} aria-label="Open menu"><Menu size={21} /></button><div className="breadcrumb">Workspace <span>/</span> <b>{page}</b></div><div className="top-actions"><div className="status-pill"><span /> Analysis engine ready</div><button className="icon-button" title="About PaperIQ" onClick={() => setSuccess('PaperIQ uses a transparent heuristic classifier. Predictions are decision support, not a substitute for educator judgment.')}><CircleHelp size={18} /></button><div className="avatar avatar-small">T</div></div></header>
        <div className="page-content">
          {error && <div className="toast error-toast"><X size={17} />{error}<button onClick={() => setError('')} aria-label="Dismiss"><X size={15} /></button></div>}
          {success && <div className="toast success-toast"><Check size={17} />{success}<button onClick={() => setSuccess('')} aria-label="Dismiss"><X size={15} /></button></div>}
          {page === 'Dashboard' && <DashboardPage dashboard={dashboard} history={history} loading={loading} onNew={() => navigate('New analysis')} onOpen={openAnalysis} onAll={() => navigate('Analysis history')} />}
          {page === 'New analysis' && <NewAnalysisPage {...{ questions, paperName, setPaperName, subject, setSubject, uploadName, fileInput, loading, onFile, onAdd: addQuestion, onEdit: editQuestion, onRemove: removeQuestion, onAnalyze: startAnalysis }} />}
          {page === 'Analysis results' && <ResultsPage analysis={analysis} loading={loading} onReview={(q) => { setSelectedQuestion(q); setReviewBloom(q.bloomLevel); setReviewDifficulty(q.difficulty) }} onDownload={downloadReport} onNew={() => navigate('New analysis')} />}
          {page === 'Analysis history' && <HistoryPage {...{ history, filteredHistory, search, setSearch, onOpen: openAnalysis, onDelete: removeAnalysis, onDownload: downloadReport }} />}
          {page === 'Question bank' && <QuestionBank bank={bank} onOpen={openAnalysis} />}
          {page === 'Reports' && <ReportsPage history={history} onOpen={openAnalysis} onDownload={downloadReport} />}
          {page === 'Settings' && <SettingsPage subject={subject} setSubject={setSubject} onSave={() => { localStorage.setItem('paperiq.subject', subject); setSuccess('Your default subject preference has been saved on this device.') }} />}
        </div>
        <footer className="footer"><span>© 2025 PaperIQ · Built for better assessment design</span><span><ShieldCheck size={14} /> Your data stays in your configured database</span></footer>
      </main>
      {selectedQuestion && <ReviewModal question={selectedQuestion} bloom={reviewBloom} setBloom={setReviewBloom} difficulty={reviewDifficulty} setDifficulty={setReviewDifficulty} onClose={() => setSelectedQuestion(null)} onSave={submitReview} loading={loading} />}
    </div>
  )
}

function PageTitle({ eyebrow, title, description, action }) {
  return <div className="page-title-row"><div><div className="eyebrow">{eyebrow}</div><h1>{title}</h1><p>{description}</p></div>{action}</div>
}
function DashboardPage({ dashboard, history, loading, onNew, onOpen, onAll }) {
  const easy = dashboard?.easy || 0, medium = dashboard?.medium || 0, hard = dashboard?.hard || 0
  const pieData = [{ name: 'Easy', value: easy, color: DIFFICULTY.EASY }, { name: 'Medium', value: medium, color: DIFFICULTY.MEDIUM }, { name: 'Hard', value: hard, color: DIFFICULTY.HARD }]
  const bloomData = BLOOM.map((level) => ({ name: pretty(level), value: dashboard?.bloomLevels?.[level] || 0 }))
  const total = dashboard?.totalQuestions || 0
  const metrics = [
    { label: 'Papers analyzed', value: dashboard?.totalPapers ?? '—', note: 'Across this workspace', icon: FileCheck2, tone: 'blue' },
    { label: 'Questions reviewed', value: dashboard?.totalQuestions ?? '—', note: 'Across all papers', icon: BookOpen, tone: 'violet' },
    { label: 'Easy questions', value: dashboard?.easy ?? '—', note: total ? `${Math.round(easy * 100 / total)}% of total` : 'No questions yet', icon: Zap, tone: 'mint' },
    { label: 'Medium questions', value: dashboard?.medium ?? '—', note: total ? `${Math.round(medium * 100 / total)}% of total` : 'No questions yet', icon: Activity, tone: 'amber' },
    { label: 'Hard questions', value: dashboard?.hard ?? '—', note: total ? `${Math.round(hard * 100 / total)}% of total` : 'No questions yet', icon: FileBarChart2, tone: 'rose' },
  ]
  return <div className="page-wrap">
    <PageTitle eyebrow="OVERVIEW" title="Good morning, educator" description="A clear view of the cognitive balance across your assessments." action={<button className="primary-button" onClick={onNew}><FilePlus2 size={17} /> New analysis</button>} />
    <div className="metric-grid">{metrics.map(({ label, value, note, icon: Icon, tone }) => <div className="metric-card" key={label}><div className={`metric-icon ${tone}`}><Icon size={18} /></div><span className="metric-label">{label}</span><strong className="metric-value">{loading ? '…' : value}</strong><span className="metric-note">{note}</span></div>)}</div>
    <div className="chart-grid">
      <section className="panel distribution-panel"><div className="panel-heading"><div><h2>Difficulty distribution</h2><p>Question breakdown across your workspace</p></div><span className="period-tag">All time <ChevronDown size={13} /></span></div>
        {total ? <div className="distribution-content"><div className="donut-wrap"><ResponsiveContainer width="100%" height={220}><PieChart><Pie data={pieData} dataKey="value" nameKey="name" innerRadius={69} outerRadius={90} paddingAngle={4} stroke="none">{pieData.map((item) => <Cell key={item.name} fill={item.color} />)}</Pie><Tooltip /></PieChart></ResponsiveContainer><div className="donut-center"><strong>{total}</strong><span>questions</span></div></div><div className="legend-list">{pieData.map((item) => <div className="legend-row" key={item.name}><span className="legend-dot" style={{ background: item.color }} /><span>{item.name}</span><strong>{item.value}</strong><small>{(item.value * 100 / total).toFixed(0)}%</small></div>)}</div></div> : <EmptyChart onAction={onNew} />}
      </section>
      <section className="panel bloom-panel"><div className="panel-heading"><div><h2>Bloom’s taxonomy</h2><p>Cognitive levels detected in analyzed questions</p></div><span className="chart-mark">6 levels</span></div>
        {total ? <div className="bloom-chart"><ResponsiveContainer width="100%" height={238}><BarChart data={bloomData} margin={{ top: 16, right: 4, left: -22, bottom: 0 }}><CartesianGrid vertical={false} stroke="#edf0f5" /><XAxis dataKey="name" axisLine={false} tickLine={false} tick={{ fontSize: 10, fill: '#858fa2' }} interval={0} /><YAxis allowDecimals={false} axisLine={false} tickLine={false} tick={{ fontSize: 10, fill: '#858fa2' }} /><Tooltip cursor={{ fill: '#f7f9fc' }} /><Bar dataKey="value" name="Questions" fill="#657cf1" radius={[5, 5, 0, 0]} barSize={24} /></BarChart></ResponsiveContainer></div> : <EmptyChart onAction={onNew} />}
      </section>
    </div>
    <section className="panel history-panel"><div className="panel-heading"><div><h2>Recent analyses</h2><p>Your latest question paper insights</p></div><button className="text-button" onClick={onAll}>View all <ArrowRight size={14} /></button></div>
      {history.length ? <div className="table-scroll"><table className="data-table"><thead><tr><th>PAPER</th><th>SUBJECT</th><th>QUESTIONS</th><th>DIFFICULTY MIX</th><th>ANALYZED</th><th /></tr></thead><tbody>{history.slice(0, 5).map((paper) => <tr key={paper.id} onClick={() => onOpen(paper.id)} className="click-row"><td><div className="paper-cell"><div className="file-icon"><FileText size={17} /></div><strong>{paper.paperName}</strong></div></td><td>{paper.subject}</td><td>{paper.totalQuestions}</td><td><DifficultyStack item={paper} /></td><td>{fmt(paper.analyzedAt)}</td><td><ArrowRight size={16} className="row-arrow" /></td></tr>)}</tbody></table></div> : <div className="empty-table"><div className="empty-illustration"><FileBarChart2 size={23} /></div><strong>Your insights start here</strong><span>Analyze a question paper to see real statistics and recent activity.</span><button className="primary-button small-button" onClick={onNew}><FilePlus2 size={15} /> Analyze your first paper</button></div>}
    </section>
  </div>
}
function EmptyChart({ onAction }) { return <div className="empty-chart"><div className="empty-illustration"><Activity size={21} /></div><strong>No analysis data yet</strong><span>Charts appear as soon as your first paper is analyzed.</span><button className="text-button" onClick={onAction}>Start an analysis <ArrowRight size={14} /></button></div> }
function DifficultyStack({ item }) {
  const total = item.totalQuestions || 1
  return <div className="stack-cell"><div className="stack-bar"><span style={{ width: `${item.easy * 100 / total}%`, background: DIFFICULTY.EASY }} /><span style={{ width: `${item.medium * 100 / total}%`, background: DIFFICULTY.MEDIUM }} /><span style={{ width: `${item.hard * 100 / total}%`, background: DIFFICULTY.HARD }} /></div><small>{item.easy}E · {item.medium}M · {item.hard}H</small></div>
}
function NewAnalysisPage({ questions, paperName, setPaperName, subject, setSubject, uploadName, fileInput, loading, onFile, onAdd, onEdit, onRemove, onAnalyze }) {
  const [dragging, setDragging] = useState(false)
  const inputRef = fileInput
  return <div className="page-wrap">
    <PageTitle eyebrow="NEW ANALYSIS" title="Understand your question paper" description="Upload a file or add questions manually. Review the extracted text before analysis." action={<div className="secure-label"><ShieldCheck size={15} /> Private & secure</div>} />
    <div className="analysis-layout"><div className="analysis-main">
      <section className="panel upload-panel"><div className="section-title"><div className="step-number">01</div><div><h2>Upload a question paper</h2><p>We’ll extract the questions for you to review.</p></div></div>
        <div className={`drop-zone ${dragging ? 'dragging' : ''}`} onDragOver={(e) => { e.preventDefault(); setDragging(true) }} onDragLeave={() => setDragging(false)} onDrop={(e) => { e.preventDefault(); setDragging(false); onFile(e.dataTransfer.files[0]) }} onClick={() => inputRef.current?.click()} role="button" tabIndex={0} onKeyDown={(e) => e.key === 'Enter' && inputRef.current?.click()}>
          <input ref={inputRef} type="file" accept=".pdf,.pptx,.docx,.txt,.png,.jpg,.jpeg" hidden onChange={(e) => { onFile(e.target.files[0]); e.target.value = '' }} />
          <div className="upload-icon">{loading ? <LoaderCircle className="spin" size={23} /> : <Upload size={23} />}</div><strong>{uploadName || 'Drop your file here, or browse'}</strong><span>{uploadName ? 'Choose another file' : 'PDF, PPTX, DOCX, TXT, PNG or JPG · Max 10 MB'}</span>
          <div className="format-pills"><span>PDF</span><span>DOCX</span><span>PPTX</span><span>TXT</span><span>Images · OCR</span></div>
        </div><div className="upload-footnote"><ShieldCheck size={14} /> Files are processed for extraction and not retained as uploaded files.</div>
      </section>
      <section className="panel questions-panel"><div className="section-title"><div className="step-number">02</div><div><h2>Review your questions <span className="count-badge">{questions.length}</span></h2><p>Edit, add or remove any questions before analyzing.</p></div><button className="outline-button add-question" onClick={onAdd}><span>+</span> Add question</button></div>
        {!questions.length ? <div className="manual-prompt"><FileText size={20} /><span>Upload a paper above, or add a question to begin manually.</span><button className="text-button" onClick={onAdd}>Add the first question <ArrowRight size={14} /></button></div> :
          <div className="question-editor">{questions.map((question, index) => <div className="question-edit-row" key={index}><span className="question-index">{String(index + 1).padStart(2, '0')}</span><textarea rows={2} maxLength={4000} value={question} onChange={(e) => onEdit(index, e.target.value)} aria-label={`Question ${index + 1}`} placeholder="Enter a complete question…" /><button className="remove-button" title="Remove question" onClick={() => onRemove(index)}><X size={16} /></button></div>)}</div>}
      </section>
    </div><aside className="panel details-panel"><div className="step-number">03</div><h2>Analysis details</h2><p className="details-desc">Give this paper a name and subject to keep your history organized.</p><label className="field-label">PAPER NAME</label><input className="text-input" value={paperName} maxLength={180} onChange={(e) => setPaperName(e.target.value)} placeholder="e.g. Midterm Assessment · Unit 3" /><label className="field-label">SUBJECT</label><input className="text-input" value={subject} maxLength={120} onChange={(e) => setSubject(e.target.value)} placeholder="e.g. Computer Science" /><div className="analysis-divider" /><div className="engine-note"><Sparkles size={16} /><div><strong>Transparent AI-assisted scoring</strong><span>Heuristics consider Bloom’s level, prompt structure and available marks. Every prediction includes a rationale.</span></div></div><button className="primary-button analyze-button" disabled={loading || !questions.length || !paperName.trim()} onClick={onAnalyze}>{loading ? <LoaderCircle size={17} className="spin" /> : <Sparkles size={17} />} Analyze {questions.length || ''} question{questions.length === 1 ? '' : 's'} <ArrowRight size={16} /></button><div className="form-hint">{!paperName.trim() ? 'Add a paper name to continue.' : !questions.length ? 'Add at least one question to continue.' : 'You can review and correct classifications afterward.'}</div></aside></div>
  </div>
}
function ResultsPage({ analysis, loading, onReview, onDownload, onNew }) {
  if (!analysis) return <div className="page-wrap"><PageTitle eyebrow="ANALYSIS RESULTS" title="Your results" description="Open an analysis from your history, or start a new one." action={<button className="primary-button" onClick={onNew}><FilePlus2 size={16} /> New analysis</button>} /><div className="panel results-empty"><div className="empty-illustration"><FileBarChart2 size={24} /></div><strong>No analysis selected</strong><span>Analyzed question papers and their results are saved in Analysis history.</span></div></div>
  const pieData = [{ name: 'Easy', value: analysis.easy, color: DIFFICULTY.EASY }, { name: 'Medium', value: analysis.medium, color: DIFFICULTY.MEDIUM }, { name: 'Hard', value: analysis.hard, color: DIFFICULTY.HARD }]
  const bloomData = BLOOM.map((level) => ({ name: pretty(level), value: analysis.questions.filter((q) => q.bloomLevel === level).length }))
  return <div className="page-wrap"><PageTitle eyebrow="ANALYSIS RESULTS" title={analysis.paperName} description={`${analysis.subject} · Analyzed ${fmt(analysis.analyzedAt)} · ${analysis.totalQuestions} questions`} action={<div className="title-actions"><button className="outline-button" onClick={() => onDownload(analysis.id, 'xlsx')}><ArrowDownToLine size={15} /> Excel</button><button className="primary-button" onClick={() => onDownload(analysis.id, 'pdf')}><ArrowDownToLine size={15} /> Download report</button></div>} />
    <div className="result-stat-grid">{pieData.map((item) => <div className="result-stat" key={item.name}><span className="result-dot" style={{ background: item.color }} /><span>{item.name}</span><strong>{item.value}</strong><small>{analysis.totalQuestions ? (item.value * 100 / analysis.totalQuestions).toFixed(1) : 0}%</small></div>)}<div className="result-stat total-stat"><span className="result-dot" style={{ background: '#637cf4' }} /><span>Total questions</span><strong>{analysis.totalQuestions}</strong><small>Analyzed</small></div></div>
    <div className="chart-grid result-charts"><section className="panel distribution-panel"><div className="panel-heading"><div><h2>Difficulty breakdown</h2><p>Predicted question-level difficulty</p></div></div><div className="distribution-content"><div className="donut-wrap"><ResponsiveContainer width="100%" height={220}><PieChart><Pie data={pieData} dataKey="value" innerRadius={68} outerRadius={91} paddingAngle={4} stroke="none">{pieData.map((item) => <Cell key={item.name} fill={item.color} />)}</Pie><Tooltip /></PieChart></ResponsiveContainer><div className="donut-center"><strong>{analysis.totalQuestions}</strong><span>questions</span></div></div><div className="legend-list">{pieData.map((item) => <div className="legend-row" key={item.name}><span className="legend-dot" style={{ background: item.color }} /><span>{item.name}</span><strong>{item.value}</strong><small>{analysis.totalQuestions ? (item.value * 100 / analysis.totalQuestions).toFixed(1) : 0}%</small></div>)}</div></div></section>
      <section className="panel bloom-panel"><div className="panel-heading"><div><h2>Bloom’s taxonomy</h2><p>Cognitive levels identified per question</p></div></div><div className="bloom-chart"><ResponsiveContainer width="100%" height={238}><BarChart data={bloomData} margin={{ top: 16, right: 4, left: -22, bottom: 0 }}><CartesianGrid vertical={false} stroke="#edf0f5" /><XAxis dataKey="name" axisLine={false} tickLine={false} tick={{ fontSize: 10, fill: '#858fa2' }} interval={0} /><YAxis allowDecimals={false} axisLine={false} tickLine={false} tick={{ fontSize: 10, fill: '#858fa2' }} /><Tooltip /><Bar dataKey="value" name="Questions" fill="#657cf1" radius={[5, 5, 0, 0]} barSize={24} /></BarChart></ResponsiveContainer></div></section></div>
    <section className="panel history-panel question-results"><div className="panel-heading"><div><h2>Question-by-question analysis</h2><p>Review the model’s rationale and correct any classifications.</p></div><span className="period-tag">{analysis.totalQuestions} questions</span></div><div className="table-scroll"><table className="data-table results-table"><thead><tr><th>NO.</th><th>QUESTION</th><th>MARKS</th><th>BLOOM LEVEL</th><th>DIFFICULTY</th><th>SCORE</th><th /></tr></thead><tbody>{analysis.questions.map((q) => <tr key={q.id} className="click-row" onClick={() => onReview(q)}><td>{String(q.questionNumber).padStart(2, '0')}</td><td className="question-text-cell"><strong>{q.text}</strong><small>{q.explanation}</small>{q.reviewRecommended && <span className="review-flag">Review suggested</span>}</td><td>{q.marks ?? '—'}</td><td><span className="bloom-pill">{pretty(q.bloomLevel)}</span>{q.reviewedBloomLevel && <small className="original-prediction">Model: {pretty(q.predictedBloomLevel)}</small>}</td><td><DifficultyBadge difficulty={q.difficulty} />{q.reviewedDifficulty && <small className="original-prediction">Model: {pretty(q.predictedDifficulty)}</small>}</td><td><div className="score-cell"><div className="score-track"><span style={{ width: `${q.complexityScore * 10}%`, background: DIFFICULTY[q.difficulty] }} /></div><small>{q.complexityScore}/10</small></div></td><td><ArrowRight size={15} className="row-arrow" /></td></tr>)}</tbody></table></div></section>
  </div>
}
function DifficultyBadge({ difficulty }) { return <span className={`difficulty-badge ${difficulty?.toLowerCase()}`}><i />{pretty(difficulty)}</span> }
function HistoryPage({ history, filteredHistory, search, setSearch, onOpen, onDelete, onDownload }) {
  const [subjectFilter, setSubjectFilter] = useState('')
  const [fromDate, setFromDate] = useState('')
  const [toDate, setToDate] = useState('')
  const subjects = [...new Set(history.map((paper) => paper.subject).filter(Boolean))].sort()
  const rows = filteredHistory.filter((item) => (!subjectFilter || item.subject === subjectFilter)
    && (!fromDate || item.analyzedAt.slice(0, 10) >= fromDate)
    && (!toDate || item.analyzedAt.slice(0, 10) <= toDate))
  const filters = <div className="history-filters"><div className="search-field"><Search size={16} /><input value={search} onChange={(e) => setSearch(e.target.value)} placeholder="Search papers…" /></div><select className="filter-select" value={subjectFilter} onChange={(e) => setSubjectFilter(e.target.value)}><option value="">All subjects</option>{subjects.map((value) => <option key={value}>{value}</option>)}</select><label className="date-filter">From<input type="date" value={fromDate} onChange={(e) => setFromDate(e.target.value)} /></label><label className="date-filter">To<input type="date" value={toDate} onChange={(e) => setToDate(e.target.value)} /></label></div>
  return <div className="page-wrap"><PageTitle eyebrow="YOUR WORKSPACE" title="Analysis history" description="Search, filter by subject or date, revisit, export or remove saved papers." action={filters} /><section className="panel history-panel"><div className="panel-heading"><div><h2>Saved analyses</h2><p>{rows.length} paper{rows.length === 1 ? '' : 's'} found</p></div></div>{rows.length ? <div className="table-scroll"><table className="data-table"><thead><tr><th>PAPER</th><th>SUBJECT</th><th>QUESTIONS</th><th>DIFFICULTY MIX</th><th>DATE</th><th>ACTIONS</th></tr></thead><tbody>{rows.map((item) => <tr key={item.id}><td className="paper-name-cell" onClick={() => onOpen(item.id)}><div className="paper-cell"><div className="file-icon"><FileText size={16} /></div><strong>{item.paperName}</strong></div></td><td>{item.subject}</td><td>{item.totalQuestions}</td><td><DifficultyStack item={item} /></td><td>{fmt(item.analyzedAt)}</td><td><div className="inline-actions"><button title="Open analysis" onClick={() => onOpen(item.id)}><ArrowRight size={15} /></button><button title="Download Excel" onClick={() => onDownload(item.id, 'xlsx')}><ArrowDownToLine size={15} /></button><button title="Delete analysis" className="delete-action" onClick={() => onDelete(item)}><X size={15} /></button></div></td></tr>)}</tbody></table></div> : <div className="empty-table"><div className="empty-illustration"><Search size={22} /></div><strong>No matching papers</strong><span>Try changing a search or filter, or analyze a new paper.</span></div>}</section></div>
}
function QuestionBank({ bank, onOpen }) {
  const [search, setSearch] = useState('')
  const [level, setLevel] = useState('ALL')
  const questions = bank
    .filter((q) => `${q.text} ${q.paperName}`.toLowerCase().includes(search.toLowerCase()) && (level === 'ALL' || q.difficulty === level))
  return <div className="page-wrap"><PageTitle eyebrow="QUESTION LIBRARY" title="Question bank" description="Search questions across your saved analyses and compare their cognitive demand." /><section className="panel history-panel"><div className="bank-controls"><div className="search-field"><Search size={16} /><input value={search} onChange={(e) => setSearch(e.target.value)} placeholder="Search question text…" /></div><select className="filter-select" value={level} onChange={(e) => setLevel(e.target.value)}><option value="ALL">All difficulty levels</option><option value="EASY">Easy</option><option value="MEDIUM">Medium</option><option value="HARD">Hard</option></select></div>{questions.length ? <div className="table-scroll"><table className="data-table results-table"><thead><tr><th>QUESTION</th><th>PAPER</th><th>BLOOM LEVEL</th><th>DIFFICULTY</th><th /></tr></thead><tbody>{questions.map((q) => <tr key={q.id} className="click-row" onClick={() => onOpen(q.paperId)}><td className="question-text-cell"><strong>{q.text}</strong><small>{q.explanation}</small></td><td>{q.paperName}</td><td><span className="bloom-pill">{pretty(q.bloomLevel)}</span></td><td><DifficultyBadge difficulty={q.difficulty} /></td><td><ArrowRight size={15} className="row-arrow" /></td></tr>)}</tbody></table></div> : <div className="empty-table"><div className="empty-illustration"><BookOpen size={22} /></div><strong>Your question bank is empty</strong><span>Questions from analyzed papers will be searchable here.</span></div>}</section></div>
}
function ReportsPage({ history, onOpen, onDownload }) {
  return <div className="page-wrap"><PageTitle eyebrow="EXPORT CENTER" title="Reports" description="Download a detailed PDF or Excel report for any saved analysis." /><div className="report-intro panel"><div className="report-icon"><FileBarChart2 size={22} /></div><div><strong>Faculty-ready reports</strong><p>Each export includes question-level classifications, marks, Bloom level, complexity score and rationale.</p></div><span className="report-format">PDF + XLSX</span></div><section className="panel history-panel"><div className="panel-heading"><div><h2>Available reports</h2><p>Generated from your saved analysis records</p></div></div>{history.length ? <div className="report-list">{history.map((item) => <div className="report-row" key={item.id}><div className="file-icon"><FileText size={17} /></div><div className="report-name"><strong>{item.paperName}</strong><span>{item.subject} · {item.totalQuestions} questions · {fmt(item.analyzedAt)}</span></div><button className="outline-button" onClick={() => onOpen(item.id)}>View analysis</button><button className="outline-button" onClick={() => onDownload(item.id, 'pdf')}><ArrowDownToLine size={15} /> PDF</button><button className="outline-button" onClick={() => onDownload(item.id, 'xlsx')}><ArrowDownToLine size={15} /> Excel</button></div>)}</div> : <div className="empty-table"><div className="empty-illustration"><FileBarChart2 size={22} /></div><strong>No reports to download</strong><span>Once an analysis is saved, its PDF and Excel reports will appear here.</span></div>}</section></div>
}
function SettingsPage({ subject, setSubject, onSave }) {
  return <div className="page-wrap"><PageTitle eyebrow="PREFERENCES" title="Settings" description="Set defaults for your local PaperIQ workspace." /><section className="panel settings-panel"><div className="settings-title"><div className="settings-icon"><Settings2 size={19} /></div><div><h2>Analysis preferences</h2><p>These preferences are saved in this browser.</p></div></div><label className="field-label">DEFAULT SUBJECT</label><input className="text-input settings-input" maxLength={120} value={subject} onChange={(e) => setSubject(e.target.value)} placeholder="General" /><span className="setting-help">This subject will be pre-filled when you start a new analysis.</span><div className="analysis-divider" /><div className="settings-note"><ShieldCheck size={17} /><span>No account system is enabled. Analysis records are stored in the application database, and this preference stays on this device.</span></div><button className="primary-button" onClick={onSave}><Check size={16} /> Save preferences</button></section></div>
}
function ReviewModal({ question, bloom, setBloom, difficulty, setDifficulty, onClose, onSave, loading }) {
  return <div className="modal-backdrop" onMouseDown={(e) => e.target === e.currentTarget && onClose()}><section className="review-modal"><div className="modal-header"><div><span className="eyebrow">QUESTION {String(question.questionNumber).padStart(2, '0')}</span><h2>Review classification</h2></div><button className="icon-button" onClick={onClose}><X size={19} /></button></div><div className="question-detail">{question.text}</div><div className="detail-meta"><span>Detected marks <strong>{question.marks ?? 'Not specified'}</strong></span><span>Complexity score <strong>{question.complexityScore}/10</strong></span></div><div className="model-prediction">Original model prediction: <strong>{pretty(question.predictedBloomLevel)} · {pretty(question.predictedDifficulty)}</strong></div><div className="rationale-box"><Sparkles size={16} /><div><strong>Model rationale</strong><p>{question.explanation}</p></div></div><label className="field-label">BLOOM’S TAXONOMY LEVEL</label><select className="text-input" value={bloom} onChange={(e) => setBloom(e.target.value)}>{BLOOM.map((level) => <option value={level} key={level}>{pretty(level)}</option>)}</select><label className="field-label">DIFFICULTY</label><select className="text-input" value={difficulty} onChange={(e) => setDifficulty(e.target.value)}><option value="EASY">Easy</option><option value="MEDIUM">Medium</option><option value="HARD">Hard</option></select><div className="review-note"><ShieldCheck size={14} /> Your correction is saved separately; the model prediction remains available for audit.</div><div className="modal-actions"><button className="outline-button" onClick={onClose}>Cancel</button><button className="primary-button" disabled={loading} onClick={onSave}>{loading ? <LoaderCircle size={16} className="spin" /> : <Check size={16} />} Save review</button></div></section></div>
}

export default App
