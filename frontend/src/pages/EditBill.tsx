import { logger } from '@/utils/logger';
import { useState, useEffect } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { useLanguage } from '@/contexts/LanguageContext';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { useToast } from '@/hooks/use-toast';
import { billService, BillWithFarmer } from '@/services/billService';
import { settingsService } from '@/services/settingsService';
import LanguageSwitch from '@/components/LanguageSwitch';
import { Banana, ArrowLeft, User, Phone, MapPin, Truck, Scale, Calculator } from 'lucide-react';
import { Link } from 'react-router-dom';
import type { SystemSettings } from '@/types';

export default function EditBill() {
    const { t } = useLanguage();
    const { toast } = useToast();
    const navigate = useNavigate();
    const { id } = useParams<{ id: string }>();

    const [loading, setLoading] = useState(false);
    const [fetching, setFetching] = useState(true);
    const [farmerName, setFarmerName] = useState('');
    const [farmerMobile, setFarmerMobile] = useState('');
    const [farmerId, setFarmerId] = useState('');
    const [address, setAddress] = useState('');
    const [vehicleNumber, setVehicleNumber] = useState('');

    const [grossWeight, setGrossWeight] = useState<number>(0);
    const [pattiWeight, setPattiWeight] = useState<number>(0);
    const [boxCount, setBoxCount] = useState<number>(0);
    const [tutWastage, setTutWastage] = useState<number>(0);
    const [ratePerKg, setRatePerKg] = useState<number>(0);
    const [majuri, setMajuri] = useState<number>(0);

    const [dandaPct, setDandaPct] = useState<number>(0.08);
    const [boxWeight, setBoxWeight] = useState<number>(1.0);
    const [settings, setSettings] = useState<SystemSettings | null>(null);

    // Live calculations
    const netWeight = Math.max(0, grossWeight - pattiWeight - (boxCount * boxWeight));
    const dandaWeight = netWeight * dandaPct;
    const finalNetWeight = netWeight + dandaWeight + tutWastage;
    const totalAmount = finalNetWeight * ratePerKg;
    const netAmount = Math.max(0, totalAmount - majuri);

    // Fetch bill and settings
    useEffect(() => {
        const controller = new AbortController();
        const fetchData = async () => {
            if (!id) return;
            try {
                const [billData, settingsData] = await Promise.all([
                    billService.getById(id) as Promise<BillWithFarmer>,
                    settingsService.getSettings()
                ]);

                if (!controller.signal.aborted) {
                    if (billData) {
                        setFarmerId(billData.farmerId);
                        setFarmerName(billData.farmer.name);
                        setFarmerMobile(billData.farmer.mobile);
                        setAddress(billData.farmer.village || '');
                        setVehicleNumber(billData.vehicleNumber || '');
                        setGrossWeight(billData.grossWeight);
                        setPattiWeight(billData.pattiWeight);
                        setBoxCount(billData.boxCount);
                        setTutWastage(billData.tutWastage);
                        setRatePerKg(billData.ratePerKg);
                        setMajuri(billData.majuri);
                        setDandaPct(billData.dandaPercentage ?? settingsData?.dandaPercentage ?? 0.08);
                        setBoxWeight(billData.boxWeightKg ?? settingsData?.boxWeightKg ?? 1.0);
                    }
                    setSettings(settingsData);
                }
            } catch (error) {
                if (!controller.signal.aborted) {
                    logger.error('Error fetching data:', error);
                    toast({ title: 'Error loading bill data', variant: 'destructive' });
                }
            } finally {
                if (!controller.signal.aborted) {
                    setFetching(false);
                }
            }
        };
        fetchData();
        return () => controller.abort();
    }, [id, toast]);

    const handleSubmit = async (e: React.FormEvent) => {
        e.preventDefault();
        if (!farmerName || !farmerMobile || grossWeight <= 0 || ratePerKg <= 0) {
            toast({ title: 'Please fill all required fields', variant: 'destructive' });
            return;
        }

        setLoading(true);
        try {
            await billService.update(id!, {
                farmerId: farmerId,
                vehicleNumber: vehicleNumber || null,
                grossWeight: grossWeight,
                pattiWeight: pattiWeight,
                boxCount: boxCount,
                tutWastage: tutWastage,
                ratePerKg: ratePerKg,
                majuri: majuri,
                dandaPercentage: dandaPct,
                boxWeightKg: boxWeight,
            });

            toast({ title: 'Bill updated successfully!' });
            navigate(`/bill/${id}`);
        } catch (error: unknown) {
            const message = error instanceof Error ? error.message : 'Error updating bill';
            toast({ title: 'Error updating bill', description: message, variant: 'destructive' });
        } finally {
            setLoading(false);
        }
    };

    if (fetching) {
        return (
            <div className="min-h-screen flex items-center justify-center bg-gray-50">
                <div className="animate-spin rounded-full h-8 w-8 border-b-2 border-yellow-500"></div>
            </div>
        );
    }

    return (
        <div className="min-h-screen bg-gradient-to-br from-background via-muted/20 to-background">
            <header className="header-bar">
                <div className="max-w-4xl mx-auto px-4 py-4 flex justify-between items-center">
                    <div className="flex items-center gap-3">
                        <Link to="/history">
                            <Button variant="ghost" size="icon" className="hover:bg-muted">
                                <ArrowLeft className="w-5 h-5 text-gray-800" />
                            </Button>
                        </Link>
                        <div className="flex items-center gap-3">
                            <div className="logo-container w-10 h-10">
                                <Banana className="w-5 h-5 text-primary-foreground" />
                            </div>
                            <span className="font-bold text-foreground text-lg">Edit Bill</span>
                        </div>
                    </div>
                    <LanguageSwitch />
                </div>
            </header>

            <main className="max-w-4xl mx-auto px-4 py-6 pb-8">
                <form onSubmit={handleSubmit} className="space-y-6">
                    <div className="form-section animate-fade-in">
                        <h2 className="text-lg font-semibold mb-5 flex items-center gap-3">
                            <div className="w-8 h-8 rounded-lg bg-primary/10 flex items-center justify-center">
                                <User className="w-4 h-4 text-primary" />
                            </div>
                            {t('farmerDetails')}
                        </h2>
                        <div className="grid grid-cols-1 md:grid-cols-2 gap-5">
                            <div>
                                <Label className="form-label">{t('farmerMobile')} *</Label>
                                <div className="relative group">
                                    <Phone className="absolute left-4 top-1/2 -translate-y-1/2 w-4 h-4 text-muted-foreground group-focus-within:text-primary transition-colors" />
                                    <Input
                                        type="tel"
                                        value={farmerMobile}
                                        disabled
                                        className="input-field pl-11 bg-muted/50 cursor-not-allowed"
                                        placeholder="Mobile number"
                                    />
                                </div>
                            </div>
                            <div>
                                <Label className="form-label">{t('farmerName')} *</Label>
                                <Input
                                    value={farmerName}
                                    disabled
                                    className="input-field bg-muted/50 cursor-not-allowed"
                                    placeholder="Farmer name"
                                />
                            </div>
                            <div>
                                <Label className="form-label">{t('address')}</Label>
                                <div className="relative group">
                                    <MapPin className="absolute left-4 top-1/2 -translate-y-1/2 w-4 h-4 text-muted-foreground group-focus-within:text-primary transition-colors" />
                                    <Input
                                        value={address}
                                        disabled
                                        className="input-field pl-11 bg-muted/50 cursor-not-allowed"
                                        placeholder="Address"
                                    />
                                </div>
                            </div>
                            <div>
                                <Label className="form-label">{t('vehicleNumber')}</Label>
                                <div className="relative group">
                                    <Truck className="absolute left-4 top-1/2 -translate-y-1/2 w-4 h-4 text-muted-foreground group-focus-within:text-primary transition-colors" />
                                    <Input
                                        value={vehicleNumber}
                                        onChange={(e) => setVehicleNumber(e.target.value)}
                                        className="input-field pl-11"
                                        placeholder="Vehicle number"
                                    />
                                </div>
                            </div>
                        </div>
                    </div>

                    <div className="form-section animate-fade-in">
                        <h2 className="text-lg font-semibold mb-5 flex items-center gap-3">
                            <div className="w-8 h-8 rounded-lg bg-primary/10 flex items-center justify-center">
                                <Scale className="w-4 h-4 text-primary" />
                            </div>
                            {t('weightCalculation')}
                        </h2>
                        <div className="grid grid-cols-2 md:grid-cols-3 gap-4">
                            <div>
                                <Label className="form-label">{t('grossWeight')} *</Label>
                                <Input
                                    type="number"
                                    value={grossWeight || ''}
                                    onChange={(e) => setGrossWeight(Number(e.target.value))}
                                    className="input-field"
                                    placeholder="0"
                                />
                            </div>
                            <div>
                                <Label className="form-label">{t('pattiWeight')}</Label>
                                <Input
                                    type="number"
                                    value={pattiWeight || ''}
                                    onChange={(e) => setPattiWeight(Number(e.target.value))}
                                    className="input-field"
                                    placeholder="0"
                                />
                            </div>
                            <div>
                                <Label className="form-label">{t('boxCount')}</Label>
                                <Input
                                    type="number"
                                    value={boxCount || ''}
                                    onChange={(e) => setBoxCount(Number(e.target.value))}
                                    className="input-field"
                                    placeholder="0"
                                />
                            </div>
                            <div>
                                <Label className="form-label">{t('netWeight')}</Label>
                                <Input
                                    type="number"
                                    value={netWeight.toFixed(2)}
                                    readOnly
                                    className="input-field bg-muted/50 font-medium"
                                />
                            </div>
                            <div>
                                <Label className="form-label">{t('dandaWeight')} ({Math.round(dandaPct * 100)}%)</Label>
                                <Input
                                    type="number"
                                    value={dandaWeight.toFixed(2)}
                                    readOnly
                                    className="input-field bg-muted/50 font-medium"
                                />
                            </div>
                            <div>
                                <Label className="form-label">{t('tutWastage')}</Label>
                                <Input
                                    type="number"
                                    value={tutWastage || ''}
                                    onChange={(e) => setTutWastage(Number(e.target.value))}
                                    className="input-field"
                                    placeholder="0"
                                />
                            </div>
                            <div className="col-span-2 md:col-span-3">
                                <Label className="form-label font-semibold text-foreground">{t('finalNetWeight')}</Label>
                                <Input
                                    type="number"
                                    value={finalNetWeight.toFixed(2)}
                                    readOnly
                                    className="input-field bg-gradient-to-r from-primary/10 to-primary/5 font-bold text-lg border-primary/30"
                                />
                            </div>
                        </div>
                    </div>

                    <div className="form-section animate-fade-in">
                        <h2 className="text-lg font-semibold mb-5 flex items-center gap-3">
                            <div className="w-8 h-8 rounded-lg bg-accent/10 flex items-center justify-center">
                                <Calculator className="w-4 h-4 text-accent" />
                            </div>
                            {t('paymentCalculation')}
                        </h2>
                        <div className="grid grid-cols-2 gap-4">
                            <div>
                                <Label className="form-label">{t('ratePerKg')} *</Label>
                                <Input
                                    type="number"
                                    value={ratePerKg || ''}
                                    onChange={(e) => setRatePerKg(Number(e.target.value))}
                                    className="input-field"
                                    placeholder="0"
                                />
                            </div>
                            <div>
                                <Label className="form-label">{t('totalAmount')}</Label>
                                <Input
                                    type="number"
                                    value={totalAmount.toFixed(2)}
                                    readOnly
                                    className="input-field bg-muted/50 font-medium"
                                />
                            </div>
                            <div>
                                <Label className="form-label">{t('majuri')}</Label>
                                <Input
                                    type="number"
                                    value={majuri || ''}
                                    onChange={(e) => setMajuri(Number(e.target.value))}
                                    className="input-field"
                                    placeholder="0"
                                />
                            </div>
                            <div>
                                <Label className="form-label font-semibold text-accent">{t('netAmount')}</Label>
                                <Input
                                    type="number"
                                    value={netAmount.toFixed(2)}
                                    readOnly
                                    className="input-field bg-gradient-to-r from-accent to-accent/80 text-accent-foreground font-bold text-xl border-0"
                                />
                            </div>
                        </div>
                    </div>

                    <Button
                        type="submit"
                        className="btn-primary w-full h-14 text-lg"
                        disabled={loading}
                    >
                        {loading ? (
                            <span className="flex items-center gap-2">
                                <span className="w-5 h-5 border-2 border-primary-foreground/30 border-t-primary-foreground rounded-full animate-spin" />
                                Updating...
                            </span>
                        ) : 'Update Bill'}
                    </Button>
                </form>
            </main>
        </div>
    );
}
