import { useCallback, useEffect, useState } from 'react';
import { reportApi } from '../api/endpoints';
import { extractApiError } from '../api/http';
import { ErrorAlert, LoadingSpinner } from '../components/StateBlocks';
import { useLiveSync } from '../context/LiveSyncContext';

export default function ReportsPage() {
  const { syncVersion } = useLiveSync();
  const [loanReport, setLoanReport] = useState(null);
  const [fineReport, setFineReport] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadReports = useCallback(async (showSpinner = false) => {
    if (showSpinner) setLoading(true);
    try {
      const [loans, fines] = await Promise.all([reportApi.getLoanReport(), reportApi.getFineReport()]);
      setLoanReport(loans);
      setFineReport(fines);
      setError('');
    } catch (err) {
      setError(extractApiError(err, 'Failed to load reports.'));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadReports(true);
  }, [loadReports]);

  useEffect(() => {
    if (syncVersion > 0) loadReports(false);
  }, [syncVersion, loadReports]);

  if (loading && !loanReport) return <LoadingSpinner label="Loading reports..." />;

  const totalLoans = loanReport?.totalLoans || 0;
  const pct = (val) => (totalLoans > 0 ? Math.round((val / totalLoans) * 100) : 0);

  const totalFinesAmt = Number(fineReport?.totalUnpaidAmount || 0) + Number(fineReport?.totalCollectedAmount || 0);
  const collectedPct = totalFinesAmt > 0 ? Math.round((Number(fineReport.totalCollectedAmount) / totalFinesAmt) * 100) : 100;

  return (
    <div>
      <div className="mb-4">
        <h1 className="h3 fw-bold mb-1">Live Analytics &amp; Reports</h1>
        <p className="text-muted small mb-0">Real-time circulation metrics and fine recovery rates.</p>
      </div>

      <ErrorAlert message={error} onDismiss={() => setError('')} />

      {loanReport && fineReport && (
        <div className="row g-4">
          <div className="col-lg-6">
            <div className="lms-card p-3 p-md-4 h-100">
              <h2 className="h5 fw-bold mb-3">Loan Distribution ({totalLoans} total)</h2>
              <div className="progress mb-3" style={{ height: 14 }}>
                <div className="progress-bar bg-success" style={{ width: `${pct(loanReport.activeLoans)}%` }} title="Active" />
                <div className="progress-bar bg-secondary" style={{ width: `${pct(loanReport.returnedLoans)}%` }} title="Returned" />
                <div className="progress-bar bg-warning" style={{ width: `${pct(loanReport.pendingLoans)}%` }} title="Pending" />
                <div className="progress-bar bg-danger" style={{ width: `${pct(loanReport.failedLoans)}%` }} title="Failed" />
              </div>

              <ul className="list-group list-group-flush">
                <li className="list-group-item px-0 d-flex justify-content-between"><span>Active Loans</span><strong className="text-success">{loanReport.activeLoans}</strong></li>
                <li className="list-group-item px-0 d-flex justify-content-between"><span>Overdue Loans</span><strong className="text-danger">{loanReport.overdueLoans}</strong></li>
                <li className="list-group-item px-0 d-flex justify-content-between"><span>Returned Loans</span><strong>{loanReport.returnedLoans}</strong></li>
                <li className="list-group-item px-0 d-flex justify-content-between"><span>Pending Sync Loans</span><strong>{loanReport.pendingLoans}</strong></li>
                <li className="list-group-item px-0 d-flex justify-content-between"><span>Failed Loans</span><strong>{loanReport.failedLoans}</strong></li>
                <li className="list-group-item px-0 d-flex justify-content-between"><span>Active Reservations</span><strong className="text-primary">{loanReport.activeReservations}</strong></li>
              </ul>
            </div>
          </div>

          <div className="col-lg-6">
            <div className="lms-card p-3 p-md-4 h-100">
              <h2 className="h5 fw-bold mb-3">Fine Recovery ({collectedPct}% collected)</h2>
              <div className="progress mb-3" style={{ height: 14 }}>
                <div className="progress-bar bg-success" style={{ width: `${collectedPct}%` }} />
                <div className="progress-bar bg-danger" style={{ width: `${100 - collectedPct}%` }} />
              </div>

              <ul className="list-group list-group-flush">
                <li className="list-group-item px-0 d-flex justify-content-between"><span>Total Fine Records</span><strong>{fineReport.totalFinesCount}</strong></li>
                <li className="list-group-item px-0 d-flex justify-content-between"><span>Unpaid Fines Count</span><strong className="text-danger">{fineReport.unpaidFinesCount}</strong></li>
                <li className="list-group-item px-0 d-flex justify-content-between"><span>Paid Fines Count</span><strong className="text-success">{fineReport.paidFinesCount}</strong></li>
                <li className="list-group-item px-0 d-flex justify-content-between"><span>Total Unpaid Amount</span><strong className="text-danger">Rs {Number(fineReport.totalUnpaidAmount).toFixed(2)}</strong></li>
                <li className="list-group-item px-0 d-flex justify-content-between"><span>Total Collected Amount</span><strong className="text-success">Rs {Number(fineReport.totalCollectedAmount).toFixed(2)}</strong></li>
              </ul>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
