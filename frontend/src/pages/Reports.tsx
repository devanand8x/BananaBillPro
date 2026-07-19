import { logger } from '@/utils/logger';
import React, { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';
import { useLanguage } from '@/contexts/LanguageContext';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { useToast } from '@/hooks/use-toast';
import { reportService, BillWithFarmer } from '@/services/billService';
import LanguageSwitch from '@/components/LanguageSwitch';
import { Banana, ArrowLeft, FileText, IndianRupee, Scale, Users, Calendar, ChevronDown, Filter, User } from 'lucide-react';
import { format } from 'date-fns';
import jsPDF from 'jspdf';
import autoTable from 'jspdf-autotable';

interface FarmerStat {
    name: string;
    mobile: string;
    billCount: number;
    totalAmount: number;
    totalWeight: number;
}

interface MonthlyReportData {
    year: number;
    month: number;
    monthName: string;
    totalBills: number;
    totalAmount: number;
    averageAmount: number;
    totalWeight: number;
    farmers: FarmerStat[];
    bills: BillWithFarmer[];
    isDateRange?: boolean;
    totalPages: number;
    totalElements: number;
    currentPage: number;
}

interface AvailableMonth {
    year: number;
    month: number;
    label: string;
}

const Reports: React.FC = () => {
    const { t } = useLanguage();
    const { toast } = useToast();

    const [loading, setLoading] = useState(false);
    const [selectedYear, setSelectedYear] = useState(new Date().getFullYear());
    const [selectedMonth, setSelectedMonth] = useState(new Date().getMonth() + 1);
    const [reportData, setReportData] = useState<MonthlyReportData | null>(null);

    // Date filter states
    const [showDateFilter, setShowDateFilter] = useState(false);
    const [startDate, setStartDate] = useState('');
    const [endDate, setEndDate] = useState('');
    const [appliedStartDate, setAppliedStartDate] = useState('');
    const [appliedEndDate, setAppliedEndDate] = useState('');
    const [allBills, setAllBills] = useState<BillWithFarmer[]>([]);
    const [availableMonths, setAvailableMonths] = useState<AvailableMonth[]>([]);
    const [page, setPage] = useState(0);
    const [hasMore, setHasMore] = useState(false);
    const [exporting, setExporting] = useState(false);

    useEffect(() => {
        const loadMetadata = () => {
            // Generate exactly the 12 months of the current year (e.g. 2026)
            const list: AvailableMonth[] = [];
            const currentDate = new Date();
            const currentYear = currentDate.getFullYear();
            const currentMonth = currentDate.getMonth() + 1;
            const monthNames = [
                "JANUARY", "FEBRUARY", "MARCH", "APRIL", "MAY", "JUNE",
                "JULY", "AUGUST", "SEPTEMBER", "OCTOBER", "NOVEMBER", "DECEMBER"
            ];
            
            // Generate January to December of current year, sorted ascending
            for (let m = 1; m <= 12; m++) {
                const label = `${monthNames[m - 1]} ${currentYear}`;
                list.push({ year: currentYear, month: m, label });
            }
            
            setAvailableMonths(list);
            
            // Default select to the current month
            setSelectedYear(currentYear);
            setSelectedMonth(currentMonth);
        };
        loadMetadata();
    }, []);

    const fetchReport = async (reset = true) => {
        if (loading && !reset) return;
        setLoading(true);
        const nextPage = reset ? 0 : page + 1;

        try {
            let data;
            const sDate = appliedStartDate;
            const eDate = appliedEndDate;

            if (sDate && eDate) {
                data = await reportService.getDateRangeReport(sDate, eDate, nextPage, 50);
            } else {
                data = await reportService.getMonthlyReport(selectedYear, selectedMonth, nextPage, 50);
            }

            if (reset) {
                setAllBills(data.bills);
                setReportData(data as MonthlyReportData);
            } else {
                setAllBills(prev => [...prev, ...data.bills]);
            }

            setPage(nextPage);
            setHasMore(nextPage < data.totalPages - 1);
        } catch (error) {
            logger.error('Error fetching report:', error);
            toast({ title: 'Error loading report', variant: 'destructive' });
        } finally {
            setLoading(false);
        }
    };

    useEffect(() => {
        if (selectedYear && selectedMonth && !appliedStartDate) {
            fetchReport(true);
        }
    }, [selectedYear, selectedMonth]);

    const formatCurrency = (amount: number) => {
        return new Intl.NumberFormat('en-IN', {
            style: 'currency',
            currency: 'INR',
            maximumFractionDigits: 0,
        }).format(amount);
    };

    const applyDateFilter = () => {
        if (!startDate || !endDate) {
            toast({ title: 'Please select both start and end dates', variant: 'destructive' });
            return;
        }
        setAppliedStartDate(startDate);
        setAppliedEndDate(endDate);
    };

    useEffect(() => {
        if (appliedStartDate && appliedEndDate) {
            fetchReport(true);
        }
    }, [appliedStartDate, appliedEndDate]);

    const clearDateFilter = () => {
        setStartDate('');
        setEndDate('');
        setAppliedStartDate('');
        setAppliedEndDate('');
        if (availableMonths && availableMonths.length > 0) {
            setSelectedYear(availableMonths[0].year);
            setSelectedMonth(availableMonths[0].month);
        }
    };

    const exportToPDF = async () => {
        if (!reportData) {
            toast({ title: 'No data to export', variant: 'destructive' });
            return;
        }

        setExporting(true);
        toast({ title: 'Preparing PDF...', description: 'Fetching all bills, please wait.' });

        try {
            // Fetch ALL bills across all pages for the PDF
            let allPdfBills: BillWithFarmer[] = [];
            let currentPdfPage = 0;
            let totalPages = 1;

            while (currentPdfPage < totalPages) {
                let data;
                if (appliedStartDate && appliedEndDate) {
                    data = await reportService.getDateRangeReport(appliedStartDate, appliedEndDate, currentPdfPage, 200);
                } else {
                    data = await reportService.getMonthlyReport(selectedYear, selectedMonth, currentPdfPage, 200);
                }

                allPdfBills = [...allPdfBills, ...data.bills];
                totalPages = data.totalPages;
                currentPdfPage++;
            }

            if (allPdfBills.length === 0) {
                toast({ title: 'No bills to export', variant: 'destructive' });
                setExporting(false);
                return;
            }

            const doc = new jsPDF();
            doc.setFontSize(20);
            doc.setTextColor(40, 40, 40);
            doc.text('Banana Bill Pro', 105, 15, { align: 'center' });

            doc.setFontSize(14);
            doc.setTextColor(80, 80, 80);
            const titleText = appliedStartDate
                ? `Report: ${format(new Date(appliedStartDate), 'dd/MM/yy')} - ${format(new Date(appliedEndDate), 'dd/MM/yy')}`
                : `Monthly Report - ${reportData.monthName} ${reportData.year}`;
            doc.text(titleText, 105, 25, { align: 'center' });

            doc.setFontSize(11);
            doc.setTextColor(60, 60, 60);
            doc.text(`Total Bills: ${reportData.totalElements ?? reportData.totalBills}`, 14, 40);
            doc.text(`Total Amount: Rs. ${reportData.totalAmount.toLocaleString('en-IN')}`, 14, 48);
            doc.text(`Total Weight: ${(reportData.totalWeight ?? 0).toFixed(2)} Kg`, 14, 56);
            doc.text(`Average Bill: Rs. ${(reportData.averageAmount ?? 0).toFixed(2)}`, 120, 40);
            doc.text(`Generated: ${format(new Date(), 'dd/MM/yyyy HH:mm')}`, 120, 48);

            const tableData = allPdfBills.map(bill => [
                bill.billNumber,
                format(new Date(bill.createdAt), 'dd/MM/yy'),
                bill.farmer.name,
                bill.finalNetWeight?.toFixed(1) || '0',
                `Rs. ${bill.netAmount.toLocaleString('en-IN')}`,
                bill.paymentStatus || 'UNPAID'
            ]);

            autoTable(doc, {
                head: [['Bill No', 'Date', 'Farmer', 'Weight (Kg)', 'Amount', 'Status']],
                body: tableData,
                startY: 65,
                styles: { fontSize: 9, cellPadding: 2 },
                headStyles: { fillColor: [76, 175, 80], textColor: 255 },
                alternateRowStyles: { fillColor: [245, 245, 245] },
            });

            const pageCount = doc.getNumberOfPages();
            for (let i = 1; i <= pageCount; i++) {
                doc.setPage(i);
                doc.setFontSize(8);
                doc.setTextColor(150, 150, 150);
                doc.text(`Page ${i} of ${pageCount} | Banana Bill Pro`, 105, doc.internal.pageSize.height - 10, { align: 'center' });
            }

            const filename = appliedStartDate
                ? `report_${appliedStartDate}_to_${appliedEndDate}.pdf`
                : `report_${reportData.monthName}_${reportData.year}.pdf`;
            doc.save(filename);
            toast({ title: 'PDF exported successfully!', description: `${allPdfBills.length} bills exported.` });
        } catch (error) {
            logger.error('Error exporting PDF:', error);
            toast({ title: 'Error exporting PDF', variant: 'destructive' });
        } finally {
            setExporting(false);
        }
    };

    return (
        <div className="min-h-screen bg-gradient-to-br from-background via-muted/20 to-background">
            <header className="header-bar">
                <div className="max-w-4xl mx-auto px-3 sm:px-4 py-3 sm:py-4 flex justify-between items-center">
                    <div className="flex items-center gap-3">
                        <Link to="/dashboard">
                            <Button variant="ghost" size="icon" className="hover:bg-muted">
                                <ArrowLeft className="w-5 h-5 text-gray-800" />
                            </Button>
                        </Link>
                        <div className="flex items-center gap-3">
                            <div className="logo-container w-10 h-10">
                                <Banana className="w-5 h-5 text-primary-foreground" />
                            </div>
                            <span className="font-bold text-foreground text-lg">{t('monthlyReports')}</span>
                        </div>
                    </div>
                    <LanguageSwitch />
                </div>
            </header>

            <main className="max-w-4xl mx-auto px-3 sm:px-4 py-4 sm:py-6 pb-6 sm:pb-8">
                <Link to="/farmer-report" className="block mb-4">
                    <Button variant="outline" className="w-full h-14 gap-3 border-2 rounded-xl border-green-500/50 bg-green-500/5 hover:bg-green-500/10 text-green-700 hover:text-green-800 transition-all">
                        <User className="w-5 h-5" />
                        {t('farmerWiseReport')}
                    </Button>
                </Link>

                <div className="form-section mb-4 sm:mb-6 animate-fade-in">
                    <div className="flex flex-col sm:flex-row gap-2 sm:gap-3">
                        <div className="flex-1">
                            <label className="text-xs text-muted-foreground mb-1 block">Select Period</label>
                            <div className="relative">
                                <select
                                    value={`${selectedYear}-${selectedMonth}`}
                                    onChange={(e) => {
                                        const parts = e.target.value.split('-');
                                        if (parts.length === 2) {
                                            setSelectedYear(Number(parts[0]));
                                            setSelectedMonth(Number(parts[1]));
                                        }
                                    }}
                                    className="w-full h-11 sm:h-12 px-3 sm:px-4 pr-10 rounded-xl border-2 border-input bg-background text-foreground text-sm sm:text-base appearance-none cursor-pointer focus:ring-2 focus:ring-primary/20 focus:border-primary transition-all"
                                >
                                    {availableMonths.map((m) => (
                                        <option key={`${m.year}-${m.month}`} value={`${m.year}-${m.month}`}>
                                            {m.label}
                                        </option>
                                    ))}
                                </select>
                                <ChevronDown className="absolute right-3 top-1/2 -translate-y-1/2 w-4 h-4 sm:w-5 sm:h-5 text-muted-foreground pointer-events-none" />
                            </div>
                        </div>
                        {reportData && (
                            <Button onClick={exportToPDF} variant="outline" disabled={exporting} className="h-11 sm:h-12 px-4 sm:px-6 gap-2 border-red-500 text-red-600 hover:bg-red-600 hover:text-white hover:border-red-600 text-sm sm:text-base mt-auto">
                                <FileText className="w-4 h-4" />
                                {exporting ? 'Exporting...' : t('exportPdf')}
                            </Button>
                        )}
                    </div>

                    {reportData && (
                        <div className="mt-4 flex flex-wrap gap-3 items-end">
                            <Button
                                variant="outline"
                                onClick={() => setShowDateFilter(!showDateFilter)}
                                className={`gap-2 h-10 rounded-xl ${showDateFilter ? 'border-yellow-400 bg-yellow-50 text-yellow-600' : 'hover:border-yellow-400'}`}
                            >
                                <Filter className="w-4 h-4" />
                                {showDateFilter ? t('hideDateFilter') : t('filterByDate')}
                            </Button>

                            {showDateFilter && (
                                <>
                                    <div>
                                        <label className="text-sm text-muted-foreground block mb-1">{t('startDate')}</label>
                                        <Input
                                            type="date"
                                            value={startDate}
                                            onChange={(e) => setStartDate(e.target.value)}
                                            className="w-40 cursor-pointer"
                                            onClick={(e) => (e.target as HTMLInputElement).showPicker?.()}
                                        />
                                    </div>
                                    <div>
                                        <label className="text-sm text-muted-foreground block mb-1">{t('endDate')}</label>
                                        <Input
                                            type="date"
                                            value={endDate}
                                            min={startDate}
                                            onChange={(e) => setEndDate(e.target.value)}
                                            className="w-40 cursor-pointer"
                                            onClick={(e) => (e.target as HTMLInputElement).showPicker?.()}
                                        />
                                    </div>
                                    <Button onClick={applyDateFilter} className="btn-primary" disabled={loading}>{t('apply')}</Button>
                                    <Button variant="outline" onClick={clearDateFilter}>{t('clearAll')}</Button>
                                </>
                            )}
                        </div>
                    )}
                </div>

                {reportData && (
                    <>
                        <div className="grid grid-cols-2 gap-2 sm:gap-3 mb-4 sm:mb-6 animate-fade-in">
                            <div className="stat-card p-3 sm:p-4">
                                <div className="flex items-center gap-1.5 sm:gap-2 mb-1 sm:mb-2">
                                    <FileText className="w-4 h-4 sm:w-5 sm:h-5 text-primary" />
                                    <span className="text-[10px] sm:text-xs text-muted-foreground">{t('totalBills')}</span>
                                </div>
                                <p className="text-lg sm:text-2xl font-bold text-foreground">{reportData.totalBills}</p>
                            </div>

                            <div className="stat-card p-3 sm:p-4">
                                <div className="flex items-center gap-1.5 sm:gap-2 mb-1 sm:mb-2">
                                    <IndianRupee className="w-4 h-4 sm:w-5 sm:h-5 text-accent" />
                                    <span className="text-[10px] sm:text-xs text-muted-foreground">{t('totalAmount')}</span>
                                </div>
                                <p className="text-base sm:text-2xl font-bold text-accent truncate">{formatCurrency(reportData.totalAmount)}</p>
                            </div>

                            <div className="stat-card p-3 sm:p-4">
                                <div className="flex items-center gap-1.5 sm:gap-2 mb-1 sm:mb-2">
                                    <Scale className="w-4 h-4 sm:w-5 sm:h-5 text-warning" />
                                    <span className="text-[10px] sm:text-xs text-muted-foreground">{t('totalWeight')}</span>
                                </div>
                                <p className="text-lg sm:text-2xl font-bold text-foreground">{(reportData.totalWeight ?? 0).toFixed(0)} kg</p>
                            </div>

                            <div className="stat-card p-3 sm:p-4">
                                <div className="flex items-center gap-1.5 sm:gap-2 mb-1 sm:mb-2">
                                    <Users className="w-4 h-4 sm:w-5 sm:h-5 text-primary" />
                                    <span className="text-[10px] sm:text-xs text-muted-foreground">{t('farmers')}</span>
                                </div>
                                <p className="text-lg sm:text-2xl font-bold text-foreground">{(reportData.farmers ?? []).length}</p>
                            </div>
                        </div>

                        {(reportData.farmers ?? []).length > 0 && (
                            <div className="form-section mb-6 animate-fade-in">
                                <h3 className="font-semibold text-foreground mb-4 flex items-center gap-2">
                                    <Users className="w-5 h-5 text-primary" />
                                    {t('topFarmers')}
                                </h3>
                                <div className="space-y-3">
                                    {(reportData.farmers ?? []).slice(0, 5).map((farmer, index) => (
                                        <div key={index} className="flex items-center justify-between p-3 bg-muted/30 rounded-lg">
                                            <div>
                                                <p className="font-medium text-foreground">{farmer.name}</p>
                                                <p className="text-sm text-muted-foreground">{farmer.mobile} • {farmer.billCount} bills</p>
                                            </div>
                                            <div className="text-right">
                                                <p className="font-bold text-accent">{formatCurrency(farmer.totalAmount)}</p>
                                                <p className="text-xs text-muted-foreground">{(farmer.totalWeight ?? 0).toFixed(0)} kg</p>
                                            </div>
                                        </div>
                                    ))}
                                </div>
                            </div>
                        )}

                        <div className="form-section animate-fade-in">
                            <h3 className="font-semibold text-foreground mb-4 flex items-center justify-between">
                                <div className="flex items-center gap-2">
                                    <FileText className="w-5 h-5 text-primary" />
                                    {appliedStartDate ? `Filtered Bills (${reportData.totalElements})` : `All Bills (${reportData.totalElements})`}
                                </div>
                                {loading && <span className="text-xs text-muted-foreground animate-pulse">Loading...</span>}
                            </h3>
                            <div className="space-y-2 max-h-[500px] overflow-y-auto">
                                {allBills.map((bill) => (
                                    <Link key={bill.id} to={`/bill/${bill.id}`}>
                                        <div className="stack-card flex items-center justify-between mb-2">
                                            <div>
                                                <p className="font-bold text-foreground">{bill.billNumber}</p>
                                                <p className="text-xs text-muted-foreground mt-1">
                                                    {bill.farmer.name} • {format(new Date(bill.createdAt), 'dd MMM yyyy')}
                                                </p>
                                            </div>
                                            <p className="font-bold text-accent">{formatCurrency(bill.netAmount)}</p>
                                        </div>
                                    </Link>
                                ))}
                                {hasMore && (
                                    <Button
                                        variant="outline"
                                        className="w-full"
                                        onClick={() => fetchReport(false)}
                                        disabled={loading}
                                    >
                                        {loading ? 'Loading...' : 'Load More'}
                                    </Button>
                                )}
                            </div>
                        </div>
                    </>
                )}

                {reportData && allBills.length === 0 && !loading && (
                    <div className="form-section text-center py-12 animate-fade-in">
                        <Calendar className="w-12 h-12 text-muted-foreground mx-auto mb-4" />
                        <p className="text-muted-foreground">No bills found for the selected period.</p>
                    </div>
                )}
            </main>
        </div>
    );
};

export default Reports;
